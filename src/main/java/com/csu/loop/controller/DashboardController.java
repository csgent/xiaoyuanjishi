package com.csu.loop.controller;

import com.csu.loop.common.Result;
import com.csu.loop.common.Role;
import com.csu.loop.security.RequireRole;
import com.csu.loop.service.DashboardService;
import com.csu.loop.vo.OverviewVO;
import com.csu.loop.vo.TrendVO;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * M11 数据看板接口：API-39 指标概览、API-40 趋势序列。
 *
 * <p>类级 {@link RequireRole} 限定管理员访问，非管理员由 LoginInterceptor 返回 10002。
 * Controller 只做参数接收与校验、调用 Service、封装 Result。</p>
 */
@RestController
@RequestMapping("/api/dashboard")
@RequireRole(Role.ADMIN)
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    /**
     * API-39：T-1 指标概览（六项指标 + meta 口径 + updatedAt）。只读 t_stat_daily。
     */
    @GetMapping("/overview")
    public Result<OverviewVO> overview() {
        return Result.ok(dashboardService.overview());
    }

    /**
     * API-40：最近 days 个自然日的发布量与成交量趋势；days 缺省 30，超过 90 返回 20001。
     */
    @GetMapping("/trend")
    public Result<TrendVO> trend(@RequestParam(value = "days", required = false) Integer days) {
        return Result.ok(dashboardService.trend(days));
    }

    /**
     * 管理员手动补偿聚合（幂等覆盖写）：date 缺省昨日，仅允许今日之前的日期。
     * 聚合完成后返回刷新后的指标概览，便于验收与任务失败重跑。
     */
    @PostMapping("/aggregate")
    public Result<OverviewVO> aggregate(
            @RequestParam(value = "date", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        dashboardService.aggregate(date);
        return Result.ok(dashboardService.overview());
    }
}
