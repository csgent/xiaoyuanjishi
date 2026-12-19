package com.csu.loop.controller;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.PageQuery;
import com.csu.loop.common.PageResult;
import com.csu.loop.common.Result;
import com.csu.loop.common.ResultCode;
import com.csu.loop.dto.ItemRequest;
import com.csu.loop.dto.ItemSearchQuery;
import com.csu.loop.dto.ItemStatusRequest;
import com.csu.loop.service.ItemFeedService;
import com.csu.loop.service.ItemSearchService;
import com.csu.loop.service.ItemService;
import com.csu.loop.vo.ItemFilterOptionsVO;
import com.csu.loop.vo.ItemCardVO;
import com.csu.loop.vo.ItemDetailVO;
import com.csu.loop.vo.ItemSearchResultVO;
import com.csu.loop.vo.MyItemVO;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

/**
 * 物品接口。只做参数接收与校验、调用 Service、封装 Result，不做业务判断。
 */
@RestController
@RequestMapping("/api/items")
public class ItemApiController {

    private static final int MAX_PAGE_SIZE = 12;
    private static final int MY_PAGE_SIZE = 12;

    private final ItemFeedService itemFeedService;
    private final ItemService itemService;
    private final ItemSearchService itemSearchService;

    public ItemApiController(ItemFeedService itemFeedService, ItemService itemService,
                             ItemSearchService itemSearchService) {
        this.itemFeedService = itemFeedService;
        this.itemService = itemService;
        this.itemSearchService = itemSearchService;
    }

    /**
     * 首页物品卡片分页。
     */
    @GetMapping
    public Result<PageResult<ItemCardVO>> list(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "6") int pageSize,
            @RequestParam(defaultValue = "all") String mode,
            @RequestParam(required = false) Integer categoryId) {
        int safePageSize = Math.min(Math.max(pageSize, 1), MAX_PAGE_SIZE);
        PageResult<ItemCardVO> page = itemFeedService.list(
                new PageQuery(pageNum, safePageSize), mode, categoryId);
        return Result.ok(page);
    }

    /**
     * API-05 发布物品，返回新物品主键，初始状态为待审核。
     */
    @PostMapping
    public Result<Integer> publish(@Valid @RequestBody(required = false) ItemRequest body,
                                   HttpSession session) {
        if (body == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "请求体不能为空");
        }
        return Result.ok(itemService.publish(session, body));
    }

    /**
     * API-09 我的物品，按状态筛选，每页 12 条。
     */
    @GetMapping("/mine")
    public Result<PageResult<MyItemVO>> mine(@RequestParam(required = false) Integer status,
                                             @RequestParam(defaultValue = "1") int pageNum,
                                             HttpSession session) {
        return Result.ok(itemService.listMine(session, status, new PageQuery(pageNum, MY_PAGE_SIZE)));
    }

    /**
     * API-31 关键词检索在售物品。分页与排序归一化由 Service 统一完成。
     */
    @GetMapping("/search")
    public Result<ItemSearchResultVO> search(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer categoryId,
            @RequestParam(required = false) String conditionLevel,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) String campus,
            @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "12") int pageSize) {
        ItemSearchQuery query = new ItemSearchQuery();
        query.setKeyword(keyword);
        query.setCategoryId(categoryId);
        query.setConditionLevel(conditionLevel);
        query.setMinPrice(minPrice);
        query.setMaxPrice(maxPrice);
        query.setCampus(campus);
        query.setSort(sort);
        query.setPageNum(pageNum);
        query.setPageSize(pageSize);
        return Result.ok(itemSearchService.search(query));
    }

    /**
     * API-32 物品筛选项字典。
     */
    @GetMapping("/filters")
    public Result<ItemFilterOptionsVO> filters() {
        return Result.ok(itemSearchService.filterOptions());
    }

    /**
     * 物品详情，已删除物品返回 30001。
     */
    @GetMapping("/{id}")
    public Result<ItemDetailVO> detail(@PathVariable Integer id, HttpSession session) {
        return Result.ok(itemService.detail(session, id));
    }

    /**
     * API-06 编辑物品，仅本人可改。
     */
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Integer id,
                               @Valid @RequestBody(required = false) ItemRequest body,
                               HttpSession session) {
        if (body == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "请求体不能为空");
        }
        itemService.update(session, id, body);
        return Result.ok();
    }

    /**
     * API-07 上下架，目标状态 1 上架、3 下架。
     */
    @PutMapping({"/{id}/status", "/{id}/shelf"})
    public Result<Void> changeStatus(@PathVariable Integer id,
                                     @Valid @RequestBody(required = false) ItemStatusRequest body,
                                     @RequestParam(required = false) Integer status,
                                     HttpSession session) {
        Integer targetStatus = body != null && body.getStatus() != null
                ? body.getStatus() : status;
        itemService.changeStatus(session, id, targetStatus);
        return Result.ok();
    }

    /**
     * API-08 删除物品，存在进行中的流转单时拒绝。
     */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Integer id, HttpSession session) {
        itemService.delete(session, id);
        return Result.ok();
    }
}
