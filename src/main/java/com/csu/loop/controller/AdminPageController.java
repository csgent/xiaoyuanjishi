package com.csu.loop.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 管理端审核工作台页面入口。
 *
 * <p>只返回页面外壳，待审列表、审核与举报处置全部调用受管理员角色保护的 API。</p>
 */
@Controller
public class AdminPageController {

    @GetMapping({"/admin", "/admin/"})
    public String admin() {
        return "admin";
    }
}
