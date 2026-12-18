package com.csu.loop.controller;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.PageQuery;
import com.csu.loop.common.PageResult;
import com.csu.loop.common.Result;
import com.csu.loop.common.ResultCode;
import com.csu.loop.dto.AppointmentCreateRequest;
import com.csu.loop.dto.AppointmentVerifyRequest;
import com.csu.loop.service.AppointmentService;
import com.csu.loop.vo.AppointmentVO;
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
 * 面交预约接口。只做参数接收与校验、调用 Service、封装 Result，不做业务判断。
 */
@RestController
@RequestMapping({"/api/appointments", "/api/appointment"})
public class AppointmentApiController {

    private final AppointmentService appointmentService;

    public AppointmentApiController(AppointmentService appointmentService) {
        this.appointmentService = appointmentService;
    }

    /**
     * API-19 创建面交预约。
     */
    @PostMapping
    public Result<AppointmentVO> create(@Valid @RequestBody(required = false) AppointmentCreateRequest body,
                                        HttpSession session) {
        if (body == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "请求体不能为空");
        }
        return Result.ok(appointmentService.create(session, body));
    }

    /**
     * API-20 核销预约，核销码一次性使用。
     */
    @PostMapping("/verify")
    public Result<AppointmentVO> verify(@Valid @RequestBody(required = false) AppointmentVerifyRequest body,
                                        HttpSession session) {
        if (body == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "请求体不能为空");
        }
        return Result.ok(appointmentService.verify(session, body));
    }

    /**
     * API-21 取消预约，双方均可操作，开始前一小时内不可取消。
     */
    @PostMapping("/{id}/cancel")
    public Result<Void> cancel(@PathVariable Integer id, HttpSession session) {
        appointmentService.cancel(session, id);
        return Result.ok();
    }

    /**
     * API-22 我的预约，可按状态筛选，每页 12 条。
     */
    @GetMapping({"/mine", "/my"})
    public Result<PageResult<AppointmentVO>> mine(@RequestParam(required = false) Integer status,
                                                  @RequestParam(defaultValue = "1") int pageNum,
                                                  HttpSession session) {
        return Result.ok(appointmentService.listMine(session, status, new PageQuery(pageNum, 12)));
    }
}
