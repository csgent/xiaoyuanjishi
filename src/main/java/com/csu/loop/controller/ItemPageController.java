package com.csu.loop.controller;

import com.csu.loop.common.SessionKeys;
import com.csu.loop.common.PageQuery;
import com.csu.loop.common.PageResult;
import com.csu.loop.service.ItemFeedService;
import com.csu.loop.service.RecommendationService;
import com.csu.loop.service.ViewUserService;
import com.csu.loop.vo.ItemCardVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 物品相关页面入口：集市列表、发布/编辑、详情、我的物品。数据统一由页面脚本经 /api 读取。
 */
@Controller
public class ItemPageController {

    private static final int MARKET_PAGE_SIZE = 12;

    private final ItemFeedService itemFeedService;
    private final RecommendationService recommendationService;
    private final ViewUserService viewUserService;

    public ItemPageController(ItemFeedService itemFeedService,
                              RecommendationService recommendationService,
                              ViewUserService viewUserService) {
        this.itemFeedService = itemFeedService;
        this.recommendationService = recommendationService;
        this.viewUserService = viewUserService;
    }

    @GetMapping("/items")
    public String market(@RequestParam(defaultValue = "1") Integer pageNum,
                         @RequestParam(defaultValue = "all") String mode,
                         @RequestParam(required = false) Integer categoryId,
                         HttpSession session, Model model) {
        int safePage = pageNum == null || pageNum < 1 ? 1 : pageNum;
        PageResult<ItemCardVO> page = itemFeedService.list(
                new PageQuery(safePage, MARKET_PAGE_SIZE), mode, categoryId);
        model.addAttribute("page", page);
        model.addAttribute("currentUser", viewUserService.currentUserSummary(session));
        model.addAttribute("categories", itemFeedService.categories());
        model.addAttribute("recommendations", recommendationService.home(session));
        model.addAttribute("mode", mode == null ? "all" : mode);
        model.addAttribute("categoryId", categoryId);
        model.addAttribute("pageTitle", "闲置集市");
        model.addAttribute("activeNav", "market");
        return "index";
    }

    @GetMapping("/items/new")
    public String create(HttpServletRequest request, HttpSession session, Model model) {
        if (session.getAttribute(SessionKeys.USER_ID) == null) {
            return loginRedirect(request);
        }
        model.addAttribute("currentUser", viewUserService.currentUserSummary(session));
        return "item-form";
    }

    @GetMapping("/items/{id:[0-9]+}")
    public String detail(@PathVariable Integer id, HttpSession session, Model model) {
        model.addAttribute("currentUser", viewUserService.currentUserSummary(session));
        model.addAttribute("itemId", id);
        return "item-detail";
    }

    @GetMapping("/items/{id:[0-9]+}/edit")
    public String edit(@PathVariable Integer id, HttpServletRequest request,
                       HttpSession session, Model model) {
        if (session.getAttribute(SessionKeys.USER_ID) == null) {
            return loginRedirect(request);
        }
        model.addAttribute("currentUser", viewUserService.currentUserSummary(session));
        model.addAttribute("itemId", id);
        return "item-form";
    }

    @GetMapping("/my-items")
    public String mine(HttpServletRequest request, HttpSession session, Model model) {
        if (session.getAttribute(SessionKeys.USER_ID) == null) {
            return loginRedirect(request);
        }
        model.addAttribute("currentUser", viewUserService.currentUserSummary(session));
        return "my-items";
    }

    static String loginRedirect(HttpServletRequest request) {
        String next = request.getRequestURI().substring(request.getContextPath().length());
        return "redirect:/login?next=" + java.net.URLEncoder.encode(next, java.nio.charset.StandardCharsets.UTF_8);
    }
}
