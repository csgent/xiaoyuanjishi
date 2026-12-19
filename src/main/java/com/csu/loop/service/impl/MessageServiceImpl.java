package com.csu.loop.service.impl;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.PageQuery;
import com.csu.loop.common.ResultCode;
import com.csu.loop.common.SessionKeys;
import com.csu.loop.mapper.MessageMapper;
import com.csu.loop.po.Message;
import com.csu.loop.service.MessageService;
import com.csu.loop.vo.MessageListVO;
import com.csu.loop.vo.MessageReadVO;
import com.csu.loop.vo.MessageUnreadVO;
import com.csu.loop.vo.MessageVO;
import jakarta.servlet.http.HttpSession;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 站内消息查询与已读实现：所有查询和更新都以会话中的当前用户为边界。
 */
@Service
public class MessageServiceImpl implements MessageService {

    private static final DateTimeFormatter TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final int MAX_BATCH_SIZE = 200;

    private final MessageMapper messageMapper;

    public MessageServiceImpl(MessageMapper messageMapper) {
        this.messageMapper = messageMapper;
    }

    @Override
    @Transactional(rollbackFor = Exception.class, readOnly = true)
    public MessageListVO list(HttpSession session, Integer isRead, PageQuery query) {
        Integer userId = requireUserId(session);
        if (isRead != null && isRead != 0 && isRead != 1) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "已读状态只能是 0（未读）或 1（已读）");
        }
        PageQuery pageQuery = query == null ? new PageQuery() : query;
        long total = messageMapper.countByUserId(userId, isRead);
        List<Message> rows = messageMapper.selectPageByUserId(
                userId, isRead, pageQuery.getOffset(), pageQuery.getPageSize());
        List<MessageVO> list = new ArrayList<>(rows.size());
        for (Message row : rows) {
            list.add(toVO(row));
        }

        MessageListVO result = new MessageListVO();
        result.setTotal(total);
        result.setPageNum(pageQuery.getPageNum());
        result.setPageSize(pageQuery.getPageSize());
        result.setTotalPages(computeTotalPages(total, pageQuery.getPageSize()));
        result.setHasPrevious(pageQuery.getPageNum() > 1);
        result.setHasNext(pageQuery.getPageNum() < result.getTotalPages());
        result.setIsRead(isRead);
        result.setUnreadCount(messageMapper.countByUserId(userId, 0));
        result.setReadCount(messageMapper.countByUserId(userId, 1));
        result.setList(list);
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class, readOnly = true)
    public MessageUnreadVO unreadCount(HttpSession session) {
        Integer userId = requireUserId(session);
        MessageUnreadVO result = new MessageUnreadVO();
        result.setUnreadCount(messageMapper.countByUserId(userId, 0));
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MessageReadVO markRead(HttpSession session, List<Integer> ids) {
        Integer userId = requireUserId(session);
        if (ids == null || ids.isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "消息ID列表不能为空");
        }
        if (ids.size() > MAX_BATCH_SIZE) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "单次最多标记 200 条消息");
        }
        LinkedHashSet<Integer> distinctIds = new LinkedHashSet<>();
        for (Integer id : ids) {
            if (id == null || id <= 0) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "消息ID必须为正整数");
            }
            distinctIds.add(id);
        }

        int updated = messageMapper.markReadByIds(userId, new ArrayList<>(distinctIds));
        MessageReadVO result = new MessageReadVO();
        result.setUpdated(updated);
        result.setRequested(distinctIds.size());
        return result;
    }

    private MessageVO toVO(Message row) {
        MessageVO vo = new MessageVO();
        vo.setId(row.getId());
        vo.setTemplateCode(row.getTemplateCode());
        vo.setContent(row.getContent());
        vo.setBizNo(row.getBizNo());
        vo.setIsRead(row.getIsRead());
        vo.setCreatedAt(row.getCreatedAt() == null ? null : TIME_FORMATTER.format(row.getCreatedAt()));
        return vo;
    }

    private int computeTotalPages(long total, int pageSize) {
        if (pageSize <= 0 || total <= 0) {
            return 0;
        }
        return (int) ((total + pageSize - 1) / pageSize);
    }

    private Integer requireUserId(HttpSession session) {
        Object value = session == null ? null : session.getAttribute(SessionKeys.USER_ID);
        if (value == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        return (Integer) value;
    }
}
