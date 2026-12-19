package com.csu.loop.controller;

import com.csu.loop.common.SessionKeys;
import com.csu.loop.service.ViewUserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 消息中心页面入口。
 */
@Controller
public class MessagePageController {

    private final ViewUserService viewUserService;

    public MessagePageController(ViewUserService viewUserService) {
        this.viewUserService = viewUserService;
    }

    @GetMapping("/messages")
    public String messages(HttpServletRequest request, HttpSession session, Model model) {
        if (session.getAttribute(SessionKeys.USER_ID) == null) {
            return ItemPageController.loginRedirect(request);
        }
        model.addAttribute("currentUser", viewUserService.currentUserSummary(session));
        return "messages";
    }
}
