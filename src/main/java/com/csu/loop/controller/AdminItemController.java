package com.csu.loop.controller;

import com.csu.loop.common.PageQuery;
import com.csu.loop.common.PageResult;
import com.csu.loop.common.Result;
import com.csu.loop.common.Role;
import com.csu.loop.dto.ItemAuditRequest;
import com.csu.loop.dto.ItemBatchApproveRequest;
import com.csu.loop.dto.ItemRejectRequest;
import com.csu.loop.security.RequireRole;
import com.csu.loop.service.ItemService;
import com.csu.loop.vo.MyItemVO;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理员物品审核接口（API-41 待审列表、API-42 批量审核与单条驳回）。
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
    public Result<Void> audit(HttpSession session,
                              @PathVariable("itemId") Integer itemId,
                              @Valid @RequestBody(required = false) ItemAuditRequest request) {
        itemService.audit(session, itemId, request);
        return Result.ok();
    }

    /**
     * 单条驳回：理由必填，状态置 3（下架）或 4（删除）。
     */
    @PostMapping("/{itemId}/reject")
    public Result<Void> reject(HttpSession session,
                               @PathVariable("itemId") Integer itemId,
                               @Valid @RequestBody(required = false) ItemRejectRequest request) {
        itemService.reject(session, itemId, request);
        return Result.ok();
    }

    /**
     * 批量通过：单事务逐条条件更新 0→1，任一条失败整批回滚。
     */
    @PostMapping({"/batch-approve", "/batch-audit"})
    public Result<Void> batchApprove(HttpSession session,
                                     @Valid @RequestBody(required = false) ItemBatchApproveRequest request) {
        itemService.batchApprove(session, request);
        return Result.ok();
    }
}
