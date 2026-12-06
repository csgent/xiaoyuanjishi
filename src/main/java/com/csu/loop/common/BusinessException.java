package com.csu.loop.common;

/**
 * 可预期的业务异常，由全局异常处理器转换为统一响应。
 *
 * <p>业务代码只抛出该异常，不直接构造 Result，保证返回结构一致。</p>
 */
public class BusinessException extends RuntimeException {

    private final ResultCode resultCode;

    public BusinessException(ResultCode resultCode) {
        super(resultCode.getMessage());
        this.resultCode = resultCode;
    }

    public BusinessException(ResultCode resultCode, String message) {
        super(message == null || message.trim().isEmpty() ? resultCode.getMessage() : message);
        this.resultCode = resultCode;
    }

    public ResultCode getResultCode() {
        return resultCode;
    }

    public int getCode() {
        return resultCode.getCode();
    }
}