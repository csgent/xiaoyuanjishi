package com.csu.loop.controller;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.Result;
import com.csu.loop.common.ResultCode;
import com.csu.loop.dto.ReviewRequest;
import com.csu.loop.service.ReviewService;
import com.csu.loop.vo.ReviewVO;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * API-29 提交评价。既支持请求体携带 orderId，也支持路径中的 orderId。
 */
@RestController
public class ReviewApiController {

    private final ReviewService reviewService;

    public ReviewApiController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @PostMapping({"/api/reviews", "/api/review", "/api/reviews/submit", "/api/review/submit"})
    public Result<ReviewVO> submit(@Valid @RequestBody(required = false) ReviewRequest request,
                                   HttpSession session) {
        if (request == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "请求体不能为空");
        }
        return Result.ok(reviewService.submit(session, request));
    }

    @PostMapping({
            "/api/orders/{orderId}/review", "/api/order/{orderId}/review",
            "/api/orders/{orderId}/reviews", "/api/order/{orderId}/reviews",
            "/api/reviews/{orderId}", "/api/review/{orderId}"
    })
    public Result<ReviewVO> submitByOrderId(@PathVariable Integer orderId,
                                            @Valid @RequestBody(required = false) ReviewRequest request,
                                            HttpSession session) {
        ReviewRequest body = request == null ? new ReviewRequest() : request;
        if (body.getOrderId() != null && !body.getOrderId().equals(orderId)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "流转单编号不一致");
        }
        body.setOrderId(orderId);
        return Result.ok(reviewService.submit(session, body));
    }
}
