package com.csu.loop.common;

/**
 * 捐赠申请状态常量。
 *
 * <p>申请只能由 0（待审核）流转到 1（已通过）或 2（已驳回），
 * 审核一次性生效，不允许回退或重复审核。</p>
 */
public final class DonationStatus {

    /** 待审核。 */
    public static final int PENDING = 0;
    /** 已通过。 */
    public static final int APPROVED = 1;
    /** 已驳回。 */
    public static final int REJECTED = 2;

    private DonationStatus() {
    }

    /**
     * 判断状态值是否在 0—2 之间。
     */
    public static boolean isValid(Integer status) {
        return status != null && status >= PENDING && status <= REJECTED;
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
                return "待审核";
            case APPROVED:
                return "已通过";
            case REJECTED:
                return "已驳回";
            default:
                return "未知";
        }
    }
}
