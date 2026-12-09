package com.csu.loop.common.util;

/**
 * 敏感信息掩码工具（P-02-07）。
 *
 * <p>用于日志与导出：学号保留前 4 后 2，手机号保留前 3 后 4。</p>
 */
public final class MaskUtil {

    private MaskUtil() {
    }

    /**
     * 学号掩码：保留前 4 位与后 2 位。
     */
    public static String account(String account) {
        if (account == null || account.isEmpty()) {
            return account;
        }
        if (account.length() <= 6) {
            return repeat('*', account.length());
        }
        int maskLength = account.length() - 6;
        return account.substring(0, 4) + repeat('*', maskLength)
                + account.substring(account.length() - 2);
    }

    /**
     * 手机号掩码：保留前 3 位与后 4 位。
     */
    public static String phone(String phone) {
        if (phone == null || phone.isEmpty()) {
            return phone;
        }
        if (phone.length() <= 7) {
            return repeat('*', phone.length());
        }
        int maskLength = phone.length() - 7;
        return phone.substring(0, 3) + repeat('*', maskLength)
                + phone.substring(phone.length() - 4);
    }

    private static String repeat(char value, int count) {
        StringBuilder builder = new StringBuilder(count);
        for (int i = 0; i < count; i++) {
            builder.append(value);
        }
        return builder.toString();
    }
}