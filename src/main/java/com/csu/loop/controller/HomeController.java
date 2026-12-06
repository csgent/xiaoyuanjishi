package com.csu.loop.controller;

import com.csu.loop.common.PageQuery;
import com.csu.loop.common.PageResult;
import com.csu.loop.service.ItemFeedService;
import com.csu.loop.vo.ItemCardVO;
import com.csu.loop.vo.UserSummaryVO;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 首页。服务端渲染首屏卡片，后续分页由 /api/items 接管。
 */
@Controller
public class HomeController {

    private static final int HOME_PAGE_SIZE = 6;

    private final ItemFeedService itemFeedService;

    public HomeController(ItemFeedService itemFeedService) {
        this.itemFeedService = itemFeedService;
    }

    @GetMapping({"/", "/index"})
    public String index(@RequestParam(defaultValue = "false") boolean empty, Model model) {
        PageResult<ItemCardVO> page = itemFeedService.list(
                new PageQuery(1, HOME_PAGE_SIZE), "all", null, empty);

        model.addAttribute("page", page);
        model.addAttribute("categories", itemFeedService.categories());
        model.addAttribute("currentUser",
                new UserSummaryVO("张同学", 98, 3, "张", "认证学生"));
        return "index";
    }
}