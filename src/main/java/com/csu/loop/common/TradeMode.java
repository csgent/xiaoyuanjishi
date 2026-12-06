package com.csu.loop.common;

import java.util.Locale;

/**
 * 物品流转方式常量。
 */
public final class TradeMode {

    /** 交换。 */
    public static final String EXCHANGE = "exchange";
    /** 寄售。 */
    public static final String CONSIGN = "consign";

    private TradeMode() {
    }

    /**
     * 判断流转方式是否合法。
     */
    public static boolean isValid(String mode) {
        return EXCHANGE.equals(mode) || CONSIGN.equals(mode);
    }

    /**
     * 去除空白并转为小写，空值返回 null。
     */
    public static String normalize(String mode) {
        if (mode == null) {
            return null;
        }
        String trimmed = mode.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        return trimmed.toLowerCase(Locale.ROOT);
    }
}