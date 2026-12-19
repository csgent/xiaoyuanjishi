package com.csu.loop.service;

import com.csu.loop.common.PageQuery;
import com.csu.loop.common.PageResult;
import com.csu.loop.vo.CreditLogVO;
import com.csu.loop.vo.CreditSummaryVO;
import jakarta.servlet.http.HttpSession;

/**
 * 诚信积分查询服务：积分摘要与本人流水。
 */
public interface CreditQueryService {

    /**
     * API-27 当前用户积分摘要，等级与发布权限按实时积分计算。
     */
    CreditSummaryVO summary(HttpSession session);

    /**
     * API-28 当前用户积分流水，按发生时间倒序分页。
     */
    PageResult<CreditLogVO> logs(HttpSession session, PageQuery query);
}
