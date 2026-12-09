package com.csu.loop.controller;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.Result;
import com.csu.loop.common.ResultCode;
import com.csu.loop.common.TraceContext;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.Locale;

/**
 * 全局异常出口：业务异常按原错误码返回，参数校验与唯一索引冲突统一映射，
 * 只有兜底分支返回 HTTP 500（body 仍是统一 Result）。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Log LOG = LogFactory.getLog(GlobalExceptionHandler.class);

    @ExceptionHandler(BusinessException.class)
    public Result<Void> handleBusinessException(BusinessException exception) {
        return Result.fail(exception.getResultCode(), exception.getMessage());
    }

    /**
     * @Valid 请求体校验失败：统一 20001，返回首个字段错误。
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<Void> handleBeanValidation(MethodArgumentNotValidException exception) {
        FieldError fieldError = exception.getBindingResult().getFieldError();
        String message = fieldError == null ? "参数校验失败" : fieldError.getDefaultMessage();
        return Result.fail(ResultCode.PARAM_ERROR, message);
    }

    /**
     * 方法参数上的约束校验失败：统一 20001，返回首个违规提示。
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public Result<Void> handleConstraintViolation(ConstraintViolationException exception) {
        for (ConstraintViolation<?> violation : exception.getConstraintViolations()) {
            return Result.fail(ResultCode.PARAM_ERROR, violation.getMessage());
        }
        return Result.fail(ResultCode.PARAM_ERROR, "参数校验失败");
    }

    /**
     * 唯一索引冲突：凭证号按 60001 返回，其余按重复提交处理。
     */
    @ExceptionHandler(DuplicateKeyException.class)
    public Result<Void> handleDuplicateKey(DuplicateKeyException exception) {
        LOG.warn("duplicate key, traceId=" + TraceContext.get());
        String detail = String.valueOf(exception.getMessage()).toLowerCase(Locale.ROOT);
        if (detail.contains("credential")) {
            return Result.fail(ResultCode.DONATION_CREDENTIAL_CONFLICT);
        }
        return Result.fail(ResultCode.REVIEW_DUPLICATE, "数据已存在，请勿重复提交");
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
     * 路径存在但 HTTP 方法不匹配：返回 405，避免被兜底异常处理成 500。
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    @ResponseStatus(HttpStatus.METHOD_NOT_ALLOWED)
    public Result<Void> handleMethodNotSupported(HttpRequestMethodNotSupportedException exception) {
        return Result.error(HttpStatus.METHOD_NOT_ALLOWED.value(), "请求方法不支持");
    }

    /**
     * 静态资源与未匹配路径统一返回 404，避免被兜底异常处理成 500。
     * NoHandlerFoundException 由 DispatcherServlet 在找不到映射时抛出。
     */
    @ExceptionHandler({NoResourceFoundException.class, NoHandlerFoundException.class})
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Result<Void> handleNotFound(Exception exception) {
        LOG.warn("no handler matched, traceId=" + TraceContext.get());
        return Result.error(HttpStatus.NOT_FOUND.value(), "接口不存在");
    }

    /**
     * 兜底：未预期异常返回 50000 且 HTTP 500，body 仍是统一 Result，避免容器 HTML 错误页。
     */
    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public Result<Void> handleUnexpected(Exception exception) {
        LOG.error("unhandled exception, traceId=" + TraceContext.get(), exception);
        return Result.fail(ResultCode.SYSTEM_ERROR, "系统繁忙，请稍后重试");
    }
}