package com.csu.loop.common;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;

/**
 * 统一响应结构。
 *
 * <p>成功时 code=0、message=ok；失败时 data 为 null、code 非 0。traceId 由统一入口写入，
 * 非请求线程可能为空。</p>
 *
 * @param <T> 业务数据类型
 */
@JsonPropertyOrder({"code", "message", "data", "traceId"})
public class Result<T> {

    public static final int SUCCESS_CODE = 0;
    public static final String SUCCESS_MESSAGE = "ok";

    private int code;
    private String message;
    private T data;
    private String traceId;

    public Result() {
        this.traceId = TraceContext.get();
    }

    public Result(int code, String message, T data) {
        this(code, message, data, TraceContext.get());
    }

    public Result(int code, String message, T data, String traceId) {
        this.code = code;
        this.message = message;
        this.data = data;
        this.traceId = traceId;
    }

    public static <T> Result<T> ok() {
        return new Result<>(SUCCESS_CODE, SUCCESS_MESSAGE, null);
    }

    public static <T> Result<T> ok(T data) {
        return new Result<>(SUCCESS_CODE, SUCCESS_MESSAGE, data);
    }

    public static <T> Result<T> fail(ResultCode resultCode) {
        return fail(resultCode, resultCode.getMessage());
    }

    public static <T> Result<T> fail(ResultCode resultCode, String message) {
        String actualMessage = message == null || message.trim().isEmpty()
                ? resultCode.getMessage()
                : message;
        return new Result<>(resultCode.getCode(), actualMessage, null);
    }

    /**
     * 兼容骨架阶段已有的调用方式。
     */
    public static <T> Result<T> success() {
        return ok();
    }

    /**
     * 兼容骨架阶段已有的调用方式。
     */
    public static <T> Result<T> success(T data) {
        return ok(data);
    }

    /**
     * 兼容骨架阶段已有的调用方式。
     */
    public static <T> Result<T> error(int code, String message) {
        return new Result<>(code, message, null);
    }

    public int getCode() {
        return code;
    }

    public void setCode(int code) {
        this.code = code;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public T getData() {
        return data;
    }

    public void setData(T data) {
        this.data = data;
    }

    public String getTraceId() {
        return traceId;
    }

    public void setTraceId(String traceId) {
        this.traceId = traceId;
    }
}