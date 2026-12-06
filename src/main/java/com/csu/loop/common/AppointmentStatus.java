package com.csu.loop.common;

/**
 * 面交预约状态常量。
 *
 * <p>预约只能由 0（待核销）流转到 1（已核销）或 2（已取消/已失效），
 * 核销码一次性使用，不允许回退。</p>
 */
public final class AppointmentStatus {

    /** 待核销。 */
    public static final int PENDING = 0;
    /** 已核销。 */
    public static final int VERIFIED = 1;
    /** 已取消或超时失效。 */
    public static final int CANCELLED = 2;

    private AppointmentStatus() {
    }

    /**
     * 判断状态值是否在 0—2 之间。
     */
    public static boolean isValid(Integer status) {
        return status != null && status >= PENDING && status <= CANCELLED;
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
                return "待核销";
            case VERIFIED:
                return "已核销";
            case CANCELLED:
                return "已取消";
            default:
                return "未知";
        }
    }
}