package com.csu.loop.common;

/**
 * 登录会话属性名。
 *
 * <p>会话只保存身份标识；角色与资料每次以数据库为准，避免会话中的旧数据继续生效。</p>
 */
public final class SessionKeys {

    public static final String USER_ID = "userId";
    public static final String ROLE = "role";
    public static final String CLUB_ID = "clubId";

    private SessionKeys() {
    }
}