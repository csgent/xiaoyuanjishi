package com.csu.loop.service;

import com.csu.loop.vo.UserSummaryVO;
import jakarta.servlet.http.HttpSession;

/**
 * 服务端页面渲染所需的当前用户摘要（昵称、信用分、未读数等）。
 */
public interface ViewUserService {

    /**
     * 当前登录用户的页头摘要；未登录、会话失效或账号停用时返回 null。
     */
    UserSummaryVO currentUserSummary(HttpSession session);
}
