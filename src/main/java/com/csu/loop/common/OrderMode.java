package com.csu.loop.common;

/**
 * 流转单模式常量（与手册 t_order.mode 对齐：0 交换、1 寄售）。
 */
public final class OrderMode {

    /** 交换。 */
    public static final Integer EXCHANGE = 0;
    /** 寄售。 */
    public static final Integer CONSIGN = 1;

    private OrderMode() {
    }
}