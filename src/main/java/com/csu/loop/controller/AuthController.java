package com.csu.loop.controller;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.Result;
import com.csu.loop.common.ResultCode;
import com.csu.loop.dto.ChangePasswordRequest;
import com.csu.loop.dto.LoginRequest;
import com.csu.loop.service.AuthService;
import com.csu.loop.vo.LoginUserVo;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证接口。
 *
 * <p>只做参数接收与校验、调用 Service、封装 Result，不做业务判断。</p>
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /**
     * API-01 登录。
     */
    @PostMapping("/login")
    public Result<LoginUserVo> login(@Valid @RequestBody(required = false) LoginRequest body,
                                     HttpServletRequest request) {
        if (body == null || !StringUtils.hasText(body.getAccount())
                || !StringUtils.hasText(body.getPassword())) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "账号和密码不能为空");
        }
        return Result.ok(authService.login(body.getAccount(), body.getPassword(), request));
    }

    /**
     * API-02 退出登录。
     */
    @PostMapping("/logout")
    public Result<Void> logout(HttpSession session) {
        authService.logout(session);
        return Result.ok();
    }

    /**
     * API-03 查询当前登录用户。
     */
    @GetMapping("/me")
    public Result<LoginUserVo> me(HttpSession session) {
        return Result.ok(authService.currentUser(session));
    }

    /**
     * API-04 修改密码。
     */
    @PutMapping("/password")
    public Result<Void> changePassword(@Valid @RequestBody(required = false) ChangePasswordRequest body,
                                       HttpSession session) {
        if (body == null || !StringUtils.hasText(body.getOldPassword())
                || !StringUtils.hasText(body.getNewPassword())) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "原密码和新密码不能为空");
        }
        authService.changePassword(session, body.getOldPassword(), body.getNewPassword());
        return Result.ok();
    }
}
