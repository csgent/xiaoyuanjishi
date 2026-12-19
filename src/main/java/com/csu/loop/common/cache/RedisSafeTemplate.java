package com.csu.loop.common.cache;

import java.time.Duration;
import java.util.Collections;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * Redis 读写安全包装（P-02-06）。
 *
 * <p>本项目的业务代码只允许通过本类访问 Redis：</p>
 * <ul>
 *   <li>读失败返回空值（{@link Optional#empty()} 或空集合），由调用方走降级分支；</li>
 *   <li>写失败只记录 warn 并累加降级计数器，绝不抛出；</li>
 *   <li>写操作必须显式传 TTL，未传或非正数直接抛 {@link IllegalArgumentException}，
 *       属于开发期约束，不吞异常；</li>
 *   <li>{@link #isDegraded()} 供页面提示降级；任一次读写成功即恢复为 false。</li>
 * </ul>
 */
@Component
public class RedisSafeTemplate {

    private static final Log LOG = LogFactory.getLog(RedisSafeTemplate.class);

    private static final long WARN_INTERVAL = 100L;

    private final StringRedisTemplate redisTemplate;
    private final AtomicLong degradedCount = new AtomicLong();
    private volatile boolean degraded;

    public RedisSafeTemplate(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /**
     * 读取字符串，失败或不存在都返回空。
     */
    public Optional<String> get(String key) {
        try {
            Optional<String> value = Optional.ofNullable(redisTemplate.opsForValue().get(key));
            markHealthy();
            return value;
        } catch (RuntimeException exception) {
            markDegraded("get", key, exception);
            return Optional.empty();
        }
    }

    /**
     * 写入字符串并设置 TTL，失败返回 false。
     */
    public boolean set(String key, String value, Duration ttl) {
        requireTtl(ttl);
        try {
            redisTemplate.opsForValue().set(key, value, ttl);
            markHealthy();
            return true;
        } catch (RuntimeException exception) {
            markDegraded("set", key, exception);
            return false;
        }
    }

    /**
     * 仅在键不存在时写入初值并设置 TTL。
     *
     * <p>true 表示本次写入成功，false 表示键已存在（可以继续原子扣减），
     * null 表示 Redis 不可用，由调用方走数据库降级路径。</p>
     */
    public Boolean setIfAbsent(String key, String value, Duration ttl) {
        requireTtl(ttl);
        try {
            Boolean valueSet = redisTemplate.opsForValue().setIfAbsent(key, value, ttl);
            markHealthy();
            return valueSet;
        } catch (RuntimeException exception) {
            markDegraded("setIfAbsent", key, exception);
            return null;
        }
    }

    /**
     * 原子自增；首次自增时设置 TTL。失败返回 null。
     */
    public Long incr(String key, Duration ttl) {
        requireTtl(ttl);
        try {
            Long value = redisTemplate.opsForValue().increment(key);
            if (value != null && value == 1L) {
                redisTemplate.expire(key, ttl);
            }
            markHealthy();
            return value;
        } catch (RuntimeException exception) {
            markDegraded("incr", key, exception);
            return null;
        }
    }

    /**
     * 原子自减；键不存在时首次结果为 -1，此时补设 TTL。失败返回 null。
     */
    public Long decr(String key, Duration ttl) {
        requireTtl(ttl);
        try {
            Long value = redisTemplate.opsForValue().decrement(key);
            if (value != null && value == -1L) {
                redisTemplate.expire(key, ttl);
            }
            markHealthy();
            return value;
        } catch (RuntimeException exception) {
            markDegraded("decr", key, exception);
            return null;
        }
    }

    /**
     * 写入有序集合成员并刷新 TTL，失败返回 false。
     */
    public boolean zadd(String key, String member, double score, Duration ttl) {
        requireTtl(ttl);
        try {
            redisTemplate.opsForZSet().add(key, member, score);
            redisTemplate.expire(key, ttl);
            markHealthy();
            return true;
        } catch (RuntimeException exception) {
            markDegraded("zadd", key, exception);
            return false;
        }
    }

    /**
     * 有序集合成员原子增量并刷新 TTL，失败返回 null。
     */
    public Double zincrby(String key, String member, double delta, Duration ttl) {
        requireTtl(ttl);
        try {
            Double score = redisTemplate.opsForZSet().incrementScore(key, member, delta);
            redisTemplate.expire(key, ttl);
            markHealthy();
            return score;
        } catch (RuntimeException exception) {
            markDegraded("zincrby", key, exception);
            return null;
        }
    }

    /**
     * 读取有序集合成员分值，成员不存在或 Redis 异常时返回 null。
     */
    public Double zscore(String key, String member) {
        try {
            Double score = redisTemplate.opsForZSet().score(key, member);
            markHealthy();
            return score;
        } catch (RuntimeException exception) {
            markDegraded("zscore", key, exception);
            return null;
        }
    }

    /**
     * 按权重倒序取成员，失败返回空集合。
     */
    public Set<String> zrevrange(String key, long start, long end) {
        try {
            Set<String> members = redisTemplate.opsForZSet().reverseRange(key, start, end);
            markHealthy();
            return members == null ? Collections.emptySet() : members;
        } catch (RuntimeException exception) {
            markDegraded("zrevrange", key, exception);
            return Collections.emptySet();
        }
    }

    /**
     * 设置过期时间，失败返回 false。
     */
    public boolean expire(String key, Duration ttl) {
        requireTtl(ttl);
        try {
            Boolean result = redisTemplate.expire(key, ttl);
            markHealthy();
            return Boolean.TRUE.equals(result);
        } catch (RuntimeException exception) {
            markDegraded("expire", key, exception);
            return false;
        }
    }

    /**
     * 删除键，失败返回 false。
     */
    public boolean delete(String key) {
        try {
            Boolean result = redisTemplate.delete(key);
            markHealthy();
            return Boolean.TRUE.equals(result);
        } catch (RuntimeException exception) {
            markDegraded("delete", key, exception);
            return false;
        }
    }

    /**
     * 是否处于降级状态：任一次 Redis 故障后为 true，恢复后为 false。
     */
    public boolean isDegraded() {
        return degraded;
    }

    /**
     * 累计降级次数，用于页面与日志观测。
     */
    public long degradedCount() {
        return degradedCount.get();
    }

    private static void requireTtl(Duration ttl) {
        if (ttl == null || ttl.isZero() || ttl.isNegative()) {
            throw new IllegalArgumentException("Redis 写操作必须指定正数 TTL");
        }
    }

    private void markHealthy() {
        degraded = false;
    }

    private void markDegraded(String operation, String key, RuntimeException exception) {
        degraded = true;
        long count = degradedCount.incrementAndGet();
        if (count == 1 || count % WARN_INTERVAL == 0) {
            LOG.warn("Redis " + operation + " 失败，已降级；key=" + key
                    + "，累计降级 " + count + " 次，原因：" + exception.getClass().getSimpleName());
        }
    }
}
