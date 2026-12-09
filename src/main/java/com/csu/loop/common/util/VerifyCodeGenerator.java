package com.csu.loop.common.util;

import java.security.SecureRandom;

/**
 * 一次性核销码生成器（C6 / P-02-07）。
 *
 * <p>8 位数字串，允许前导零；使用 SecureRandom 避免可预测序列。唯一性由
 * t_appointment.verify_code 唯一索引兜底。</p>
 */
public final class VerifyCodeGenerator {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int UPPER_BOUND = 100_000_000;

    private VerifyCodeGenerator() {
    }

    /**
     * 生成 8 位数字核销码，不足 8 位以 0 补齐。
     */
    public static String next() {
        return String.format("%08d", RANDOM.nextInt(UPPER_BOUND));
    }
}