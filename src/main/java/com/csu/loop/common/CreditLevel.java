package com.csu.loop.common;

/**
 * 诚信积分等级与发布门槛。
 *
 * <p>等级只在读取时按实时积分计算，不落库，也不维护单独的发布权限标记。</p>
 */
public enum CreditLevel {

    EXCELLENT("优秀", 90),
    GOOD("良好", 70),
    NORMAL("一般", 60),
    RESTRICTED("受限", Integer.MIN_VALUE);

    /** 发布物品的最低信用分。 */
    public static final int PUBLISH_MIN_SCORE = 60;

    private final String label;
    private final int minScore;

    CreditLevel(String label, int minScore) {
        this.label = label;
        this.minScore = minScore;
    }

    /**
     * 按积分实时判定等级：90+ 优秀、70—89 良好、60—69 一般、60 以下受限。
     */
    public static CreditLevel fromScore(Integer score) {
        int value = score == null ? 0 : score;
        if (value >= EXCELLENT.minScore) {
            return EXCELLENT;
        }
        if (value >= GOOD.minScore) {
            return GOOD;
        }
        if (value >= NORMAL.minScore) {
            return NORMAL;
        }
        return RESTRICTED;
    }

    /**
     * 当前积分是否达到发布门槛。
     */
    public static boolean canPublish(Integer score) {
        return score != null && score >= PUBLISH_MIN_SCORE;
    }

    public String getLabel() {
        return label;
    }
}
