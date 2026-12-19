package com.csu.loop.controller;

import com.csu.loop.service.ViewUserService;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 登录页面入口。登录接口仍由 /api/auth 提供；平台不开放自助注册。
 */
@Controller
public class AuthPageController {

    private final ViewUserService viewUserService;

    public AuthPageController(ViewUserService viewUserService) {
        this.viewUserService = viewUserService;
    }

    @GetMapping("/login")
    public String login(@RequestParam(required = false) String next,
                        HttpSession session, Model model) {
        model.addAttribute("currentUser", viewUserService.currentUserSummary(session));
        model.addAttribute("mode", "login");
        model.addAttribute("next", next == null ? "" : next);
        return "auth";
    }

}
