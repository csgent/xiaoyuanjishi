package com.csu.loop.controller;

import com.csu.loop.common.Result;
import com.csu.loop.common.Role;
import com.csu.loop.dto.ReportHandleRequest;
import com.csu.loop.security.RequireRole;
import com.csu.loop.service.ReportService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理员举报处置接口（API-43）。
 */
@RestController
@RequestMapping("/api/admin/reports")
@RequireRole(Role.ADMIN)
public class AdminReportController {

    private final ReportService reportService;

    public AdminReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    /**
     * 处置举报：accepted=true 成立（扣发布人分并下架物品），false 不成立（关闭并通知举报人）。
     */
    @PostMapping("/{reportId}/handle")
    public Result<Void> handle(HttpSession session,
                               @PathVariable("reportId") Integer reportId,
                               @Valid @RequestBody(required = false) ReportHandleRequest request) {
        reportService.handle(session, reportId, request);
        return Result.ok();
    }
}
