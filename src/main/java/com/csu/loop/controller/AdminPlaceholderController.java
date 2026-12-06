package com.csu.loop.controller;

import com.csu.loop.common.Result;
import com.csu.loop.common.ResultCode;
import com.csu.loop.common.Role;
import com.csu.loop.security.RequireRole;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理员接口占位。
 *
 * <p>真实的管理端接口尚未实现，此占位仅用于验证 {@link RequireRole} 的角色拦截：
 * 非管理员访问 /api/admin/** 返回 10002，管理员访问返回占位提示。</p>
 */
@RestController
@RequestMapping("/api/admin")
@RequireRole(Role.ADMIN)
public class AdminPlaceholderController {

    @RequestMapping({"", "/**"})
    public Result<Void> notImplemented() {
        return Result.fail(ResultCode.SYSTEM_ERROR, "管理员接口尚未实现");
    }
}