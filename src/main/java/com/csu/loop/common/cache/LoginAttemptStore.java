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
 * <p>计数写入 Redis 键 {@code loop:login:fail:{account}}（INCR 原子自增，整数计数，TTL 15 分钟）；
 * 第 5 次失败达到阈值时把键的 TTL 续满 15 分钟作为锁定期，期间任何尝试都返回锁定。
 * Redis 不可用时自动退化为进程内 Map（compute 原子更新）并记录 warn，保证单机仍能限制暴力尝试。</p>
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
     * 记录一次密码错误；Redis 可用时用 INCR 原子计数，达到阈值后续满 TTL 形成锁定窗口。
     * Redis 不可用时走本地 Map 的 compute 原子更新，避免读改写丢计数。
     */
    public void recordFailure(String account) {
        long now = System.currentTimeMillis();
        if (redisAllowed()) {
            String key = RedisKeyBuilder.loginFail(account);
            Long failedCount = redisSafeTemplate.incr(key, RedisKeyBuilder.LOGIN_FAIL_TTL);
            if (failedCount != null) {
                boolean locked = failedCount >= MAX_FAILED_ATTEMPTS;
                if (locked) {
                    // 第 5 次失败起把 TTL 续满一个锁定期，避免计数窗口先过期导致锁定提前解除。
                    redisSafeTemplate.expire(key, RedisKeyBuilder.LOGIN_FAIL_TTL);
                }
                // 本地镜像一份，Redis 稍后故障时降级路径仍能识别已锁定账号。
                fallback.put(account, new Attempt((int) Math.min(failedCount, Integer.MAX_VALUE),
                        locked ? now + LOCK_MILLIS : 0L, now));
                return;
            }
            degradedRetryAfter = System.currentTimeMillis() + DEGRADED_RETRY_MILLIS;
        }
        recordLocalFailure(account, now);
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

    private void recordLocalFailure(String account, long now) {
        fallback.compute(account, (key, current) -> {
            Attempt normalized = normalize(current);
            int failedCount = normalized != null && now - normalized.lastFailureAt <= WINDOW_MILLIS
                    ? normalized.failedCount + 1 : 1;
            long lockedUntil = failedCount >= MAX_FAILED_ATTEMPTS ? now + LOCK_MILLIS : 0L;
            return new Attempt(failedCount, lockedUntil, now);
        });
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

    private Attempt parse(String raw) {
        if (raw == null) {
            return null;
        }
        String text = raw.trim();
        long now = System.currentTimeMillis();
        try {
            // 新格式：Redis INCR 维护的整数失败次数，达到阈值即视为锁定（键 TTL 即锁定期）。
            int failedCount = Integer.parseInt(text);
            return new Attempt(failedCount,
                    failedCount >= MAX_FAILED_ATTEMPTS ? Long.MAX_VALUE : 0L, now);
        } catch (NumberFormatException ignored) {
            // 兼容旧版 "failedCount|lockedUntil|lastFailureAt" 序列化格式，待其 TTL 自然过期。
        }
        String[] parts = text.split("\\|");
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
