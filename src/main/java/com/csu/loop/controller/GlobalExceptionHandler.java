package com.csu.loop.controller;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.Result;
import com.csu.loop.common.ResultCode;
import com.csu.loop.common.TraceContext;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * 全局异常出口：业务异常按原错误码返回，容器上传超限统一映射为 20003。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Log LOG = LogFactory.getLog(GlobalExceptionHandler.class);

    @ExceptionHandler(BusinessException.class)
    public Result<Void> handleBusinessException(BusinessException exception) {
        return Result.fail(exception.getResultCode(), exception.getMessage());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public Result<Void> handleTypeMismatch(MethodArgumentTypeMismatchException exception) {
        return Result.fail(ResultCode.PARAM_ERROR, "参数格式不正确");
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public Result<Void> handleUnreadableBody(HttpMessageNotReadableException exception) {
        return Result.fail(ResultCode.PARAM_ERROR, "请求体格式不正确");
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public Result<Void> handleMaxUploadSize(MaxUploadSizeExceededException exception) {
        return Result.fail(ResultCode.IMAGE_SIZE_EXCEEDED);
    }

    /**
     * 缺失必填参数或上传文件时返回 400，避免落到兜底分支变成 50000。
     */
    @ExceptionHandler({MissingServletRequestPartException.class,
            MissingServletRequestParameterException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Result<Void> handleMissingParameter(Exception exception) {
        return Result.error(HttpStatus.BAD_REQUEST.value(), "缺少必要的请求参数");
    }

    /**
     * 非 multipart 请求访问上传接口时返回 400。
     */
    @ExceptionHandler(MultipartException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Result<Void> handleMultipart(MultipartException exception) {
        return Result.error(HttpStatus.BAD_REQUEST.value(), "请求不是合法的文件上传请求");
    }

    /**
     * 静态资源与未匹配路径统一返回 404，避免被兜底异常处理成 500。
     */
    @ExceptionHandler(NoResourceFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Result<Void> handleNoResource(NoResourceFoundException exception) {
        return Result.error(HttpStatus.NOT_FOUND.value(), "资源不存在");
    }

    /**
     * 兜底：任何未预期异常都返回统一 Result，HTTP 状态保持 200，避免容器 HTML 错误页。
     */
    @ExceptionHandler(Exception.class)
    public Result<Void> handleUnexpected(Exception exception) {
        LOG.error("unhandled exception, traceId=" + TraceContext.get(), exception);
        return Result.fail(ResultCode.SYSTEM_ERROR, "系统繁忙，请稍后重试");
    }
}