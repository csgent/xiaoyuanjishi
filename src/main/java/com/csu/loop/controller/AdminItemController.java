package com.csu.loop.controller;

import com.csu.loop.common.PageQuery;
import com.csu.loop.common.PageResult;
import com.csu.loop.common.Result;
import com.csu.loop.common.Role;
import com.csu.loop.dto.ItemAuditRequest;
import com.csu.loop.security.RequireRole;
import com.csu.loop.service.ItemService;
import com.csu.loop.vo.MyItemVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理员物品审核接口（补充接口，用于闭合 M02「审核后变在售」验收）。
 */
@RestController
@RequestMapping("/api/admin/items")
@RequireRole(Role.ADMIN)
public class AdminItemController {

    private final ItemService itemService;

    public AdminItemController(ItemService itemService) {
        this.itemService = itemService;
    }

    /**
     * 待审核物品分页，按提交时间正序。
     */
    @GetMapping
    public Result<PageResult<MyItemVO>> pending(PageQuery query) {
        return Result.ok(itemService.listPending(query));
    }

    /**
     * 审核：通过置为在售，驳回置为已下架。
     */
    @PostMapping("/{itemId}/audit")
    public Result<Void> audit(@PathVariable Integer itemId,
                              @Valid @RequestBody(required = false) ItemAuditRequest request) {
        itemService.audit(itemId, request == null ? null : request.getApproved());
        return Result.ok();
    }
}
