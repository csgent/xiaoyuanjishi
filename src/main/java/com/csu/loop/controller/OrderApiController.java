package com.csu.loop.controller;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.PageQuery;
import com.csu.loop.common.PageResult;
import com.csu.loop.common.Result;
import com.csu.loop.common.ResultCode;
import com.csu.loop.dto.OrderCancelRequest;
import com.csu.loop.dto.OrderConsignRequest;
import com.csu.loop.dto.OrderExchangeRequest;
import com.csu.loop.service.OrderService;
import com.csu.loop.vo.OrderVO;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 流转接口。只做参数接收与校验、调用 Service、封装 Result，不做业务判断。
 */
@RestController
@RequestMapping({"/api/orders", "/api/order"})
public class OrderApiController {

    private final OrderService orderService;

    public OrderApiController(OrderService orderService) {
        this.orderService = orderService;
    }

    /**
     * API-10 发起交换。
     */
    @PostMapping("/exchange")
    public Result<OrderVO> exchange(@Valid @RequestBody(required = false) OrderExchangeRequest body,
                                    HttpSession session) {
        if (body == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "请求体不能为空");
        }
        return Result.ok(orderService.exchange(session, body));
    }

    /**
     * API-11 发起寄售。
     */
    @PostMapping("/consign")
    public Result<OrderVO> consign(@Valid @RequestBody(required = false) OrderConsignRequest body,
                                   HttpSession session) {
        if (body == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "请求体不能为空");
        }
        return Result.ok(orderService.consign(session, body));
    }

    /**
     * API-12 确认流转单，仅接收方操作。
     */
    @PostMapping("/{id}/confirm")
    public Result<Void> confirm(@PathVariable Integer id, HttpSession session) {
        orderService.confirm(session, id);
        return Result.ok();
    }

    /**
     * API-13 取消流转单，双方均可操作。
     */
    @PostMapping("/{id}/cancel")
    public Result<Void> cancel(@PathVariable Integer id,
                               @Valid @RequestBody(required = false) OrderCancelRequest body,
                               @RequestParam(required = false) String reason,
                               HttpSession session) {
        String value = body != null && body.getReason() != null ? body.getReason() : reason;
        orderService.cancel(session, id, value);
        return Result.ok();
    }

    /**
     * API-14 我的流转单，可按状态筛选，每页 12 条。
     */
    @GetMapping({"/mine", "/my"})
    public Result<PageResult<OrderVO>> mine(@RequestParam(required = false) Integer status,
                                             @RequestParam(defaultValue = "1") int pageNum,
                                             HttpSession session) {
        return Result.ok(orderService.listMine(session, status, new PageQuery(pageNum, 12)));
    }
}
