package com.csu.loop.common.cache;

import java.time.Duration;

/**
 * Redis 键名集中生成器（P-02-06）。
 *
 * <p>所有 Redis 键必须经本类生成，业务代码禁止自行拼接字符串；键名与设计文档
 * 一致，不得随意改名。TTL 常量同时在这里定义，避免各处过期时间各写一套。</p>
 */
public final class RedisKeyBuilder {

    /** 用户标签权重（ZSet）：30 天过期。 */
    public static final Duration TAG_USER_TTL = Duration.ofDays(30);

    /** 校区热门榜（ZSet）：1 小时过期。 */
    public static final Duration HOT_CAMPUS_TTL = Duration.ofHours(1);

    /** 物品浏览量计数（String）：1 天过期。 */
    public static final Duration ITEM_VIEW_TTL = Duration.ofDays(1);

    /** 活动剩余名额（String）：活动结束后 7 天过期。 */
    public static final Duration ACTIVITY_QUOTA_TTL = Duration.ofDays(7);

    /** 登录失败计数（String）：15 分钟过期。 */
    public static final Duration LOGIN_FAIL_TTL = Duration.ofMinutes(15);

    private static final String TAG_USER_PREFIX = "loop:tag:user:";
    private static final String HOT_CAMPUS_PREFIX = "loop:hot:";
    private static final String ITEM_VIEW_PREFIX = "loop:item:view:";
    private static final String ACTIVITY_QUOTA_PREFIX = "loop:activity:quota:";
    private static final String LOGIN_FAIL_PREFIX = "loop:login:fail:";

    private RedisKeyBuilder() {
    }

    /**
     * 用户标签权重键：loop:tag:user:{userId}。
     */
    public static String userTag(Integer userId) {
        requireValue(userId, "userId");
        return TAG_USER_PREFIX + userId;
    }

    /**
     * 校区热门榜键：loop:hot:{campus}。
     */
    public static String hot(String campus) {
        requireText(campus, "campus");
        return HOT_CAMPUS_PREFIX + campus.trim();
    }

    /**
     * 物品浏览量键：loop:item:view:{itemId}。
     */
    public static String itemView(Integer itemId) {
        requireValue(itemId, "itemId");
        return ITEM_VIEW_PREFIX + itemId;
    }

    /**
     * 活动剩余名额键：loop:activity:quota:{actId}。
     */
    public static String quota(Integer actId) {
        requireValue(actId, "actId");
        return ACTIVITY_QUOTA_PREFIX + actId;
    }

    /**
     * 登录失败计数键：loop:login:fail:{account}。
     */
    public static String loginFail(String account) {
        requireText(account, "account");
        return LOGIN_FAIL_PREFIX + account.trim();
    }

    private static void requireValue(Integer value, String name) {
        if (value == null) {
            throw new IllegalArgumentException(name + " 不能为空");
        }
    }

    private static void requireText(String value, String name) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(name + " 不能为空");
        }
    }
}