package com.csu.loop.service;

import com.csu.loop.common.PageQuery;
import com.csu.loop.vo.MessageListVO;
import com.csu.loop.vo.MessageReadVO;
import com.csu.loop.vo.MessageUnreadVO;
import jakarta.servlet.http.HttpSession;
import java.util.List;

/**
 * 站内消息查询与已读服务（API-36—API-38）。
 */
public interface MessageService {

    /**
     * 当前用户的消息分页，按时间倒序；isRead 为 0/1 时只返回对应分组，为空返回全部。
     */
    MessageListVO list(HttpSession session, Integer isRead, PageQuery query);

    /**
     * 当前用户的未读消息数。
     */
    MessageUnreadVO unreadCount(HttpSession session);

    /**
     * 批量标记当前用户的消息为已读，其他用户的消息不受影响。
     */
    MessageReadVO markRead(HttpSession session, List<Integer> ids);
}
