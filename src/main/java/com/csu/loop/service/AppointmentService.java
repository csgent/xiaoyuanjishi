package com.csu.loop.service;

import com.csu.loop.common.PageQuery;
import com.csu.loop.common.PageResult;
import com.csu.loop.dto.AppointmentCreateRequest;
import com.csu.loop.dto.AppointmentVerifyRequest;
import com.csu.loop.vo.AppointmentVO;
import jakarta.servlet.http.HttpSession;

/**
 * 面交预约服务：创建、核销、取消与我的预约。
 *
 * <p>名额占用、核销与取消全部使用条件更新，保证并发下不超发、核销码只生效一次。</p>
 */
public interface AppointmentService {

    /**
     * API-19 创建预约：仅已确认流转单可预约，同一时段同一自提点上限 10 单。
     */
    AppointmentVO create(HttpSession session, AppointmentCreateRequest request);

    /**
     * API-20 核销：按核销码找到预约，校验状态、有效期与流转单号后完成流转。
     */
    AppointmentVO verify(HttpSession session, AppointmentVerifyRequest request);

    /**
     * API-21 取消：预约开始前一小时内不可取消，取消后释放时段名额。
     */
    void cancel(HttpSession session, Integer appointmentId);

    /**
     * API-22 我的预约：查询本人作为流转单发起方或接收方的预约。
     */
    PageResult<AppointmentVO> listMine(HttpSession session, Integer status, PageQuery query);
}