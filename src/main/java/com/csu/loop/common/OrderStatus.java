package com.csu.loop.common;

import java.util.Set;

/**
 * 流转单状态常量与流转白名单。
 *
 * <p>只允许 0→1、1→2、2→3、0→4、1→4、2→4、2→5 这七种流转，其余组合一律拒绝。</p>
 */
public final class OrderStatus {

    /** 待确认。 */
    public static final int PENDING = 0;
    /** 已确认。 */
    public static final int CONFIRMED = 1;
    /** 待面交。 */
    public static final int MEETING = 2;
    /** 已完成。 */
    public static final int COMPLETED = 3;
    /** 已取消。 */
    public static final int CANCELLED = 4;
    /** 已违约。 */
    public static final int BREACH = 5;

    private static final Set<String> ALLOWED_TRANSITIONS = Set.of(
            "0>1", "1>2", "2>3", "0>4", "1>4", "2>4", "2>5");

    private OrderStatus() {
    }

    /**
     * 判断状态值是否在 0—5 之间。
     */
    public static boolean isValid(Integer status) {
        return status != null && status >= PENDING && status <= BREACH;
    }

    /**
     * 判断是否为白名单内的流转。
     */
    public static boolean isAllowed(Integer fromStatus, Integer toStatus) {
        if (!isValid(fromStatus) || !isValid(toStatus)) {
            return false;
        }
        return ALLOWED_TRANSITIONS.contains(fromStatus + ">" + toStatus);
    }

    /**
     * 状态的中文说明。
     */
    public static String text(Integer status) {
        if (status == null) {
            return null;
        }
        switch (status) {
            case PENDING:
                return "待确认";
            case CONFIRMED:
                return "已确认";
            case MEETING:
                return "待面交";
            case COMPLETED:
                return "已完成";
            case CANCELLED:
                return "已取消";
            case BREACH:
                return "已违约";
            default:
                return "未知";
        }
    }
}