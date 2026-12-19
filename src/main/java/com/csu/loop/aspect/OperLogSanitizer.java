package com.csu.loop.aspect;

import com.csu.loop.common.util.MaskUtil;
import com.csu.loop.po.OperLog;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 操作日志脱敏与字段限长。所有日志在进入内存队列前都要经过这里。
 */
public final class OperLogSanitizer {

    public static final int USER_NAME_MAX_LENGTH = 30;
    public static final int ROLE_MAX_LENGTH = 20;
    public static final int OPER_TYPE_MAX_LENGTH = 50;
    public static final int OPER_DESC_MAX_LENGTH = 255;
    public static final int CLIENT_IP_MAX_LENGTH = 50;

    /** 连续 8～12 位数字视为学号（11 位且以 1 开头按手机号处理）。 */
    private static final Pattern NUMBER_TOKEN =
            Pattern.compile("(?<!\\d)(\\d{8,12})(?!\\d)");

    private OperLogSanitizer() {
    }

    public static void sanitize(OperLog log) {
        sanitize(log, null);
    }

    /**
     * @param knownStudentNo 当前操作人的学号；即使不是纯数字也会做精确替换
     */
    public static void sanitize(OperLog log, String knownStudentNo) {
        if (log == null) {
            return;
        }
        log.setUserName(clean(log.getUserName(), knownStudentNo, USER_NAME_MAX_LENGTH));
        log.setRole(limit(trimToNull(log.getRole()), ROLE_MAX_LENGTH));
        log.setOperType(limit(trimToNull(log.getOperType()), OPER_TYPE_MAX_LENGTH));
        log.setOperDesc(clean(log.getOperDesc(), knownStudentNo, OPER_DESC_MAX_LENGTH));
        log.setClientIp(limit(trimToNull(log.getClientIp()), CLIENT_IP_MAX_LENGTH));
    }

    /**
     * 查询与导出时对历史数据再做一次脱敏，避免旧数据绕过入队前脱敏。
     */
    public static String maskStudentNumbers(String text) {
        return mask(text, null);
    }

    private static String clean(String value, String knownStudentNo, int maxLength) {
        return limit(mask(trimToNull(value), knownStudentNo), maxLength);
    }

    private static String mask(String text, String knownStudentNo) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        String masked = text;
        if (knownStudentNo != null && !knownStudentNo.isEmpty()
                && masked.contains(knownStudentNo)) {
            masked = masked.replace(knownStudentNo, MaskUtil.account(knownStudentNo));
        }
        Matcher matcher = NUMBER_TOKEN.matcher(masked);
        StringBuffer result = new StringBuffer(masked.length());
        while (matcher.find()) {
            String value = matcher.group(1);
            String replacement = value.length() == 11 && value.charAt(0) == '1'
                    ? MaskUtil.phone(value) : MaskUtil.account(value);
            matcher.appendReplacement(result, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String limit(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }
}
