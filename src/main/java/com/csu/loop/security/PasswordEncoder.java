package com.csu.loop.security;

/**
 * 密码摘要与校验的唯一入口。
 *
 * <p>业务代码禁止自行比较密码，登录、改密等场景一律调用 {@link #matches}，
 * 新增摘要算法时只需替换实现。</p>
 */
public interface PasswordEncoder {

    /**
     * 生成密码摘要。
     *
     * @param rawPassword 明文密码
     * @return 摘要字符串
     */
    String encode(CharSequence rawPassword);

    /**
     * 校验明文密码与已存摘要是否匹配。
     *
     * @param rawPassword     明文密码
     * @param encodedPassword 数据库中保存的摘要
     * @return 匹配返回 true
     */
    boolean matches(CharSequence rawPassword, String encodedPassword);
}