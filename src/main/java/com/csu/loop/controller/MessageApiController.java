package com.csu.loop.controller;

import com.csu.loop.common.PageQuery;
import com.csu.loop.common.Result;
import com.csu.loop.dto.MessageReadRequest;
import com.csu.loop.service.MessageService;
import com.csu.loop.vo.MessageListVO;
import com.csu.loop.vo.MessageReadVO;
import com.csu.loop.vo.MessageUnreadVO;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * API-36 消息列表、API-37 未读数、API-38 批量已读。
 *
 * <p>控制器只接收参数并委托 Service；当前用户一律取自会话，不接受客户端指定。</p>
 */
@RestController
@RequestMapping({"/api/messages", "/api/message"})
public class MessageApiController {

    private final MessageService messageService;

    public MessageApiController(MessageService messageService) {
        this.messageService = messageService;
    }

    /**
     * API-36 消息列表：按时间倒序分页，isRead 按已读未读分组筛选。
     */
    @GetMapping({"", "/", "/list"})
    public Result<MessageListVO> list(@RequestParam(required = false) Integer isRead,
                                      PageQuery query,
                                      HttpSession session) {
        return Result.ok(messageService.list(session, isRead, query));
    }

    /**
     * API-37 当前用户未读消息数。
     */
    @GetMapping({"/unread-count", "/unreadCount", "/unread"})
    public Result<MessageUnreadVO> unreadCount(HttpSession session) {
        return Result.ok(messageService.unreadCount(session));
    }

    /**
     * API-38 批量标记已读，请求体为 {"ids":[1,2]}，也兼容查询参数 ids=1,2。
     */
    @RequestMapping(value = {"/read", "/batch-read", "/read/batch"},
            method = {RequestMethod.PUT, RequestMethod.POST, RequestMethod.PATCH})
    public Result<MessageReadVO> markRead(@Valid @RequestBody(required = false) MessageReadRequest body,
                                          @RequestParam(name = "ids", required = false) List<Integer> ids,
                                          HttpSession session) {
        List<Integer> targetIds = body != null && body.getIds() != null ? body.getIds() : ids;
        return Result.ok(messageService.markRead(session, targetIds));
    }
}
