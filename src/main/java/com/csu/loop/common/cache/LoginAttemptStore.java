package com.csu.loop.common.cache;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.ResultCode;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.springframework.stereotype.Component;

/**
 * 登录失败计数与锁定状态（M01 / P-02-06）。
 *
 * <p>计数写入 Redis 键 {@code loop:login:fail:{account}}，TTL 15 分钟；
 * Redis 不可用时自动退化为进程内 Map 并记录 warn，保证单机仍能限制暴力尝试。
 * 锁定语义：连续 5 次密码错误，锁定 15 分钟。</p>
 */
@Component
public class LoginAttemptStore {

    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final long WINDOW_MILLIS = 15 * 60 * 1000L;
    private static final long LOCK_MILLIS = 15 * 60 * 1000L;
    private static final long DEGRADED_RETRY_MILLIS = 30_000L;
    private static final char FIELD_SEPARATOR = '|';

    private final RedisSafeTemplate redisSafeTemplate;
    private final ConcurrentMap<String, Attempt> fallback = new ConcurrentHashMap<>();
    private volatile long degradedRetryAfter;

    public LoginAttemptStore(RedisSafeTemplate redisSafeTemplate) {
        this.redisSafeTemplate = redisSafeTemplate;
    }

    /**
     * 账号处于锁定期时抛出 10003。
     */
    public void ensureNotLocked(String account) {
        Attempt attempt = load(account);
        if (attempt != null && attempt.lockedUntil > System.currentTimeMillis()) {
            throw new BusinessException(ResultCode.ACCOUNT_LOCKED);
        }
    }

    /**
     * 记录一次密码错误；达到阈值时写入锁定截止时间。
     */
    public void recordFailure(String account) {
        long now = System.currentTimeMillis();
        Attempt current = load(account);
        int failedCount = current != null && now - current.lastFailureAt <= WINDOW_MILLIS
                ? current.failedCount + 1 : 1;
        long lockedUntil = failedCount >= MAX_FAILED_ATTEMPTS ? now + LOCK_MILLIS : 0L;
        save(account, new Attempt(failedCount, lockedUntil, now));
    }

    /**
     * 登录成功后清除失败计数。
     */
    public void clear(String account) {
        fallback.remove(account);
        redisSafeTemplate.delete(RedisKeyBuilder.loginFail(account));
    }

    /**
     * 当前是否处于 Redis 降级状态，便于登录日志观测。
     */
    public boolean isDegraded() {
        return redisSafeTemplate.isDegraded();
    }

    private Attempt load(String account) {
        Attempt local = fallback.get(account);
        if (!redisAllowed()) {
            return normalize(local);
        }
        Optional<String> raw = redisSafeTemplate.get(RedisKeyBuilder.loginFail(account));
        if (redisSafeTemplate.isDegraded()) {
            degradedRetryAfter = System.currentTimeMillis() + DEGRADED_RETRY_MILLIS;
            return normalize(local);
        }
        if (raw.isEmpty()) {
            return normalize(local);
        }
        return parse(raw.get());
    }

    private void save(String account, Attempt attempt) {
        fallback.put(account, attempt);
        if (!redisAllowed()) {
            return;
        }
        boolean saved = redisSafeTemplate.set(RedisKeyBuilder.loginFail(account),
                serialize(attempt), RedisKeyBuilder.LOGIN_FAIL_TTL);
        if (!saved) {
            degradedRetryAfter = System.currentTimeMillis() + DEGRADED_RETRY_MILLIS;
        }
    }

    private boolean redisAllowed() {
        return !redisSafeTemplate.isDegraded() || System.currentTimeMillis() >= degradedRetryAfter;
    }

    private Attempt normalize(Attempt attempt) {
        if (attempt == null) {
            return null;
        }
        long now = System.currentTimeMillis();
        if (attempt.lockedUntil > now) {
            return attempt;
        }
        if (now - attempt.lastFailureAt > WINDOW_MILLIS) {
            return null;
        }
        return attempt;
    }

    private String serialize(Attempt attempt) {
        return attempt.failedCount + String.valueOf(FIELD_SEPARATOR)
                + attempt.lockedUntil + FIELD_SEPARATOR + attempt.lastFailureAt;
    }

    private Attempt parse(String raw) {
        String[] parts = raw.split("\\|");
        if (parts.length != 3) {
            return null;
        }
        try {
            return new Attempt(Integer.parseInt(parts[0]),
                    Long.parseLong(parts[1]), Long.parseLong(parts[2]));
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    /**
     * 一次失败尝试的快照。
     */
    private static final class Attempt {

        private final int failedCount;
        private final long lockedUntil;
        private final long lastFailureAt;

        private Attempt(int failedCount, long lockedUntil, long lastFailureAt) {
            this.failedCount = failedCount;
            this.lockedUntil = lockedUntil;
            this.lastFailureAt = lastFailureAt;
        }
    }
}