package com.csu.loop.controller;

import com.csu.loop.service.ViewUserService;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 搜索页入口。查询条件从地址栏参数读取，由 search.js 调用 /api/items/search。
 */
@Controller
public class SearchPageController {

    private final ViewUserService viewUserService;

    public SearchPageController(ViewUserService viewUserService) {
        this.viewUserService = viewUserService;
    }

    @GetMapping("/search")
    public String search(HttpSession session, Model model) {
        model.addAttribute("currentUser", viewUserService.currentUserSummary(session));
        return "search";
    }
}
