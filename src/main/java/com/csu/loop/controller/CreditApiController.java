package com.csu.loop.controller;

import com.csu.loop.common.PageQuery;
import com.csu.loop.common.PageResult;
import com.csu.loop.common.Result;
import com.csu.loop.service.CreditQueryService;
import com.csu.loop.vo.CreditLogVO;
import com.csu.loop.vo.CreditSummaryVO;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * API-27 积分摘要、API-28 积分流水。控制器只接收参数并委托 Service。
 */
@RestController
public class CreditApiController {

    private final CreditQueryService creditQueryService;

    public CreditApiController(CreditQueryService creditQueryService) {
        this.creditQueryService = creditQueryService;
    }

    @GetMapping({
            "/api/credits/summary", "/api/credit/summary",
            "/api/credits/overview", "/api/credit/overview"
    })
    public Result<CreditSummaryVO> summary(HttpSession session) {
        return Result.ok(creditQueryService.summary(session));
    }

    @GetMapping({
            "/api/credits/logs", "/api/credit/logs",
            "/api/credits/log", "/api/credit/log",
            "/api/credits/records", "/api/credit/records"
    })
    public Result<PageResult<CreditLogVO>> logs(PageQuery query, HttpSession session) {
        return Result.ok(creditQueryService.logs(session, query));
    }
}
