package com.csu.loop.common;

/**
 * 当前请求的链路追踪 ID。
 *
 * <p>由统一入口写入，业务代码只读，请求结束后必须清理。</p>
 */
public final class TraceContext {

    private static final ThreadLocal<String> HOLDER = new ThreadLocal<>();

    private TraceContext() {
    }

    public static void set(String traceId) {
        HOLDER.set(traceId);
    }

    public static String get() {
        return HOLDER.get();
    }

    public static void clear() {
        HOLDER.remove();
    }
}