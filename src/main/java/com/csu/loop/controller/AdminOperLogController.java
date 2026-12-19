package com.csu.loop.controller;

import com.csu.loop.common.PageResult;
import com.csu.loop.common.Result;
import com.csu.loop.common.Role;
import com.csu.loop.dto.OperLogQuery;
import com.csu.loop.security.RequireRole;
import com.csu.loop.service.OperLogService;
import com.csu.loop.vo.OperLogVO;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.OutputStream;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * API-46 操作日志查询、API-47 导出 Excel，仅管理员可访问。
 */
@RestController
@RequestMapping({"/api/admin/oper-logs", "/api/admin/oper-log", "/api/admin/logs"})
@RequireRole(Role.ADMIN)
public class AdminOperLogController {

    private final OperLogService operLogService;

    public AdminOperLogController(OperLogService operLogService) {
        this.operLogService = operLogService;
    }

    /**
     * API-46 按操作人、类型、时间范围分页查询；默认近七天，超过一年返回 20001。
     */
    @GetMapping
    public Result<PageResult<OperLogVO>> list(OperLogQuery query) {
        return Result.ok(operLogService.query(query));
    }

    /**
     * API-47 以与列表相同的筛选条件导出全部匹配记录为 xlsx。
     */
    @GetMapping("/export")
    public void export(OperLogQuery query, HttpServletResponse response) throws IOException {
        byte[] excel = operLogService.exportExcel(query);
        response.setContentType(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setHeader("Content-Disposition", "attachment; filename=\"oper-logs.xlsx\"");
        response.setContentLength(excel.length);
        OutputStream out = response.getOutputStream();
        out.write(excel);
        out.flush();
    }
}
