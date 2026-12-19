package com.csu.loop.controller;

import com.csu.loop.common.PageQuery;
import com.csu.loop.common.PageResult;
import com.csu.loop.service.ItemFeedService;
import com.csu.loop.service.RecommendationService;
import com.csu.loop.service.ViewUserService;
import com.csu.loop.vo.ItemCardVO;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 首页。服务端渲染首屏卡片，后续分页由 /api/items 接管。
 */
@Controller
public class HomeController {

    private static final int HOME_PAGE_SIZE = 6;

    private final ItemFeedService itemFeedService;
    private final RecommendationService recommendationService;
    private final ViewUserService viewUserService;

    public HomeController(ItemFeedService itemFeedService,
                          RecommendationService recommendationService,
                          ViewUserService viewUserService) {
        this.itemFeedService = itemFeedService;
        this.recommendationService = recommendationService;
        this.viewUserService = viewUserService;
    }

    @GetMapping({"/", "/index"})
    public String index(HttpSession session, Model model) {
        PageResult<ItemCardVO> page = itemFeedService.list(
                new PageQuery(1, HOME_PAGE_SIZE), "all", null);

        model.addAttribute("page", page);
        model.addAttribute("categories", itemFeedService.categories());
        model.addAttribute("recommendations", recommendationService.home(session));
        model.addAttribute("currentUser", viewUserService.currentUserSummary(session));
        return "index";
    }
}
