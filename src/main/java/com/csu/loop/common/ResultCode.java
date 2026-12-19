package com.csu.loop.common;

/**
 * 业务错误码。
 *
 * <p>码值按业务域分段：身份 10001-10006、参数 20001-20003、物品 30001-30004、
 * 流转 40001-40004、预约 50001-50004、捐赠 60001-60003、信用 70001-70002、
 * 技能 80001-80003、举报 90001-90002、活动 90001 及 90003-90005，
 * 系统异常统一为 50000。</p>
 *
 * <p>活动报名重复码 90001 是需求指定的对外契约，与历史举报不存在码复用同一数值；
 * 两者均为明确建 {@link BusinessException} 抛出，不通过数值反查枚举，message 可区分。</p>
 */
public enum ResultCode {

    /* ==================== 身份类 10001-10006 ==================== */
    UNAUTHORIZED(10001, "未登录"),
    FORBIDDEN(10002, "无权限"),
    LOGIN_FAILED(10003, "账号或密码错误"),
    ACCOUNT_DISABLED(10004, "账号已停用"),
    OLD_PASSWORD_ERROR(10005, "原密码错误"),
    ACCOUNT_LOCKED(10006, "账号已锁定，请稍后再试"),

    /* ==================== 参数类 20001-20003 ==================== */
    PARAM_ERROR(20001, "参数错误"),
    IMAGE_TYPE_INVALID(20002, "图片类型不支持"),
    IMAGE_SIZE_EXCEEDED(20003, "图片大小超过5MB"),

    /* ==================== 物品类 30001-30004 ==================== */
    ITEM_NOT_FOUND(30001, "物品不存在"),
    ITEM_STATUS_INVALID(30002, "物品状态不允许"),
    ITEM_LOCKED(30003, "物品已被抢先"),
    ITEM_PUBLISH_LIMIT(30004, "在售物品数量超限"),

    /* ==================== 流转类 40001-40004 ==================== */
    ORDER_NOT_FOUND(40001, "流转单不存在"),
    ORDER_STATUS_INVALID(40002, "流转单状态不允许"),
    ORDER_ITEM_LOCKED(40003, "物品已被抢先"),
    ORDER_SELF_INVITE(40004, "不能邀约自己"),

    /* ==================== 预约类 50001-50004 ==================== */
    APPOINTMENT_FULL(50001, "预约时段已满"),
    VERIFY_CODE_INVALID(50002, "核销码无效"),
    APPOINTMENT_NOT_FOUND(50003, "预约不存在"),
    APPOINTMENT_CANCEL_EXPIRED(50004, "预约开始前一小时内不可取消"),

    /* ==================== 捐赠类 60001-60003 ==================== */
    DONATION_CREDENTIAL_CONFLICT(60001, "捐赠凭证号冲突"),
    DONATION_CLUB_MISMATCH(60002, "无权审核其他社团的申请"),
    DONATION_NOT_FOUND(60003, "捐赠申请不存在"),

    /* ==================== 信用类 70001-70002 ==================== */
    REVIEW_DUPLICATE(70001, "重复评价"),
    REVIEW_EXPIRED(70002, "超过评价期限"),

    /* ==================== 技能类 80001-80003 ==================== */
    SKILL_NOT_FOUND(80001, "技能不存在或已关闭"),
    SKILL_SELF_INVITE(80002, "不能邀约自己"),
    SKILL_NO_OFFER(80003, "请先发布可提供技能"),

    /* ==================== 举报类 90001-90002 ==================== */
    REPORT_NOT_FOUND(90001, "举报不存在"),
    REPORT_STATUS_INVALID(90002, "举报状态不允许"),

    /* ==================== 活动类 90001、90003-90005 ==================== */
    ACTIVITY_ALREADY_JOINED(90001, "已报名该活动"),
    ACTIVITY_NOT_FOUND(90003, "活动不存在"),
    ACTIVITY_FULL(90004, "活动名额已满"),
    ACTIVITY_ENDED(90005, "活动已结束或已取消"),

    /* ==================== 系统兜底 ==================== */
    SYSTEM_ERROR(50000, "系统异常");

    private final int code;
    private final String message;

    ResultCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }
}
