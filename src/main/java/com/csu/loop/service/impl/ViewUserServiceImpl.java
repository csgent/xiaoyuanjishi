package com.csu.loop.service.impl;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.ResultCode;
import com.csu.loop.common.Role;
import com.csu.loop.service.AuthService;
import com.csu.loop.service.MessageService;
import com.csu.loop.service.ViewUserService;
import com.csu.loop.vo.LoginUserVo;
import com.csu.loop.vo.MessageUnreadVO;
import com.csu.loop.vo.UserSummaryVO;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Service;

/**
 * 页头用户摘要，数据全部来自当前会话与数据库。
 */
@Service
public class ViewUserServiceImpl implements ViewUserService {

    private final AuthService authService;
    private final MessageService messageService;

    public ViewUserServiceImpl(AuthService authService, MessageService messageService) {
        this.authService = authService;
        this.messageService = messageService;
    }

    @Override
    public UserSummaryVO currentUserSummary(HttpSession session) {
        if (session == null) {
            return null;
        }
        try {
            LoginUserVo user = authService.currentUser(session);
            int unread = 0;
            try {
                MessageUnreadVO unreadVO = messageService.unreadCount(session);
                if (unreadVO != null) {
                    unread = (int) unreadVO.getUnreadCount();
                }
            } catch (BusinessException exception) {
                if (exception.getResultCode() != ResultCode.UNAUTHORIZED) {
                    throw exception;
                }
            }
            String nickname = user.getNickname() == null ? "" : user.getNickname().trim();
            if (nickname.isEmpty()) {
                nickname = "同学";
            }
            UserSummaryVO summary = new UserSummaryVO(nickname, user.getCreditScore(), unread,
                    nickname.substring(0, 1), roleLabel(user.getRole()));
            summary.setId(user.getId());
            summary.setRole(user.getRole());
            return summary;
        } catch (BusinessException exception) {
            ResultCode code = exception.getResultCode();
            if (code == ResultCode.UNAUTHORIZED || code == ResultCode.ACCOUNT_DISABLED) {
                return null;
            }
            throw exception;
        }
    }

    private String roleLabel(String role) {
        if (role == null) {
            return "用户";
        }
        if (Role.STUDENT.equals(role)) {
            return "学生";
        }
        if (Role.CLUB.equals(role)) {
            return "公益社团";
        }
        if (Role.ADMIN.equals(role)) {
            return "管理员";
        }
        return "用户";
    }
}
