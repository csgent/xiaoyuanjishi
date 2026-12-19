package com.csu.loop.service;

import com.csu.loop.dto.CreditAppealRequest;
import com.csu.loop.vo.CreditAppealVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * 积分申诉受理服务。
 */
public interface CreditAppealService {

    /**
     * API-30 提交积分申诉，写入 t_oper_log（oper_type=CREDIT_APPEAL）待管理员人工处理。
     */
    CreditAppealVO submit(HttpSession session, CreditAppealRequest request, HttpServletRequest httpRequest);
}
