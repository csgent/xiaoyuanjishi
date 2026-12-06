package com.csu.loop.service;

import com.csu.loop.vo.LoginUserVo;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * 登录态与密码服务。
 *
 * <p>所有涉及当前用户的操作都以会话中的 userId 为目标，不接受调用方传入用户 id，
 * 资源归属校验在本层完成。</p>
 */
public interface AuthService {

    /**
     * 登录：校验账号、状态与密码后装载会话。
     *
     * @param account  登录账号
     * @param password 明文密码
     * @param request  当前请求，用于轮换会话
     * @return 登录用户信息
     */
    LoginUserVo login(String account, String password, HttpServletRequest request);

    /**
     * 退出登录：销毁当前会话。
     */
    void logout(HttpSession session);

    /**
     * 查询当前登录用户。
     */
    LoginUserVo currentUser(HttpSession session);

    /**
     * 修改当前登录用户的密码。
     */
    void changePassword(HttpSession session, String oldPassword, String newPassword);
}