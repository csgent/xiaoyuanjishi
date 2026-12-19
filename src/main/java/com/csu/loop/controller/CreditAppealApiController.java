package com.csu.loop.controller;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.Result;
import com.csu.loop.common.ResultCode;
import com.csu.loop.dto.CreditAppealRequest;
import com.csu.loop.service.CreditAppealService;
import com.csu.loop.vo.CreditAppealVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * API-30 提交积分申诉。
 */
@RestController
public class CreditAppealApiController {

    private final CreditAppealService creditAppealService;

    public CreditAppealApiController(CreditAppealService creditAppealService) {
        this.creditAppealService = creditAppealService;
    }

    @PostMapping({
            "/api/credits/appeals", "/api/credit/appeals",
            "/api/credits/appeal", "/api/credit/appeal",
            "/api/appeals", "/api/appeal",
            "/api/credits/appeals/submit", "/api/credit/appeals/submit",
            "/api/credits/appeal/submit", "/api/credit/appeal/submit",
            "/api/appeals/submit", "/api/appeal/submit"
    })
    public Result<CreditAppealVO> submit(@Valid @RequestBody(required = false) CreditAppealRequest request,
                                         HttpSession session, HttpServletRequest httpRequest) {
        if (request == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "请求体不能为空");
        }
        return Result.ok(creditAppealService.submit(session, request, httpRequest));
    }
}
