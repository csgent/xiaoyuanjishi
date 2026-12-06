package com.csu.loop.security;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 声明访问接口所需的角色。
 *
 * <p>标注在类上表示该控制器全部方法的默认要求，标注在方法上表示方法级要求；
 * 方法级注解优先于类级注解。未标注的接口只校验登录态。</p>
 */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequireRole {

    /**
     * 允许访问的角色，命中任意一个即可。
     */
    String[] value();
}