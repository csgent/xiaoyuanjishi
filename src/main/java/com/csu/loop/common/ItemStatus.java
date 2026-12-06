package com.csu.loop.common;

/**
 * 物品状态常量。
 *
 * <p>数据库与接口中只允许这五个取值，越界一律拒绝。</p>
 */
public final class ItemStatus {

    /** 待审核。 */
    public static final int PENDING = 0;
    /** 在售。 */
    public static final int ON_SALE = 1;
    /** 已锁定。 */
    public static final int LOCKED = 2;
    /** 已下架。 */
    public static final int OFF_SHELF = 3;
    /** 已删除。 */
    public static final int DELETED = 4;

    private ItemStatus() {
    }

    /**
     * 判断状态值是否在 0—4 之间。
     */
    public static boolean isValid(Integer status) {
        return status != null && status >= PENDING && status <= DELETED;
    }
}