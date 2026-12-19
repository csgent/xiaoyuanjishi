package com.csu.loop.aspect.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 标记需要记录操作日志的业务方法。
 *
 * <p>日志由切面在方法成功返回后提交；方法抛出异常时不会留下日志。</p>
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface OperLog {

    /**
     * 操作类型，例如 ITEM_AUDIT、REPORT_HANDLE。为空时使用方法名。
     */
    String operType() default "";

    /**
     * 未在方法内通过 {@code OperLogContext.record} 提供明细时使用的操作描述。
     */
    String operDesc() default "";
}
