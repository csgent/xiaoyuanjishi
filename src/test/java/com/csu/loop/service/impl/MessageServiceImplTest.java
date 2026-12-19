package com.csu.loop.service.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.PageQuery;
import com.csu.loop.common.ResultCode;
import com.csu.loop.common.SessionKeys;
import com.csu.loop.mapper.MessageMapper;
import com.csu.loop.po.Message;
import com.csu.loop.vo.MessageListVO;
import com.csu.loop.vo.MessageReadVO;
import com.csu.loop.vo.MessageUnreadVO;
import com.csu.loop.vo.MessageVO;
import jakarta.servlet.http.HttpSession;
import java.lang.reflect.Proxy;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.Before;
import org.junit.Test;

/**
 * 消息列表、未读数和批量已读的服务层测试，使用内存 Mapper 模拟 SQL 语义。
 */
public class MessageServiceImplTest {

    private InMemoryMessageMapper mapper;
    private MessageServiceImpl service;

    @Before
    public void setUp() {
        mapper = new InMemoryMessageMapper();
        service = new MessageServiceImpl(mapper);
    }

    @Test
    public void listReturnsTimeDescendingPageWithReadAndUnreadCounts() {
        seed(1, 2, 0, "old", 10, 0);
        seed(2, 2, 1, "read", 10, 2);
        seed(3, 2, 0, "middle", 10, 1);
        seed(4, 3, 0, "other user", 10, 3);

        MessageListVO page1 = service.list(session(2), null, new PageQuery(1, 2));

        assertEquals(3L, page1.getTotal());
        assertEquals(1, page1.getPageNum());
        assertEquals(2, page1.getPageSize());
        assertEquals(2, page1.getTotalPages());
        assertFalse(page1.isHasPrevious());
        assertTrue(page1.isHasNext());
        assertNull(page1.getIsRead());
        assertEquals(2L, page1.getUnreadCount());
        assertEquals(1L, page1.getReadCount());
        assertEquals(Arrays.asList(2, 3), page1.getList().stream().map(MessageVO::getId).collect(Collectors.toList()));
        MessageVO first = page1.getList().get(0);
        assertEquals("read", first.getContent());
        assertEquals("模板", first.getTemplateCode());
        assertEquals("BIZ-2", first.getBizNo());
        assertEquals(Integer.valueOf(1), first.getIsRead());
        assertEquals("2026-12-19 10:02:00", first.getCreatedAt());
        assertEquals(0L, mapper.lastOffset);
        assertEquals(2, mapper.lastPageSize);

        MessageListVO page2 = service.list(session(2), null, new PageQuery(2, 2));
        assertEquals(3L, page2.getTotal());
        assertEquals(2, page2.getTotalPages());
        assertTrue(page2.isHasPrevious());
        assertFalse(page2.isHasNext());
        assertEquals(Collections.singletonList(1), page2.getList().stream().map(MessageVO::getId).collect(Collectors.toList()));
        assertEquals(2L, mapper.lastOffset);
    }

    @Test
    public void listFiltersByReadGroupWhileCountsStayForWholeUser() {
        seed(1, 2, 0, "old", 10, 0);
        seed(2, 2, 1, "read", 10, 2);
        seed(3, 2, 0, "new", 10, 1);
        seed(4, 3, 0, "other", 10, 3);

        MessageListVO unread = service.list(session(2), 0, new PageQuery(1, 12));
        assertEquals(2L, unread.getTotal());
        assertEquals(Integer.valueOf(0), unread.getIsRead());
        assertEquals(Arrays.asList(3, 1), unread.getList().stream().map(MessageVO::getId).collect(Collectors.toList()));
        assertEquals(2L, unread.getUnreadCount());
        assertEquals(1L, unread.getReadCount());
        assertEquals(1, unread.getTotalPages());
        assertFalse(unread.isHasNext());

        MessageListVO read = service.list(session(2), 1, new PageQuery(1, 12));
        assertEquals(1L, read.getTotal());
        assertEquals(Integer.valueOf(1), read.getIsRead());
        assertEquals(Collections.singletonList(2), read.getList().stream().map(MessageVO::getId).collect(Collectors.toList()));
        assertEquals(2L, read.getUnreadCount());
        assertEquals(1L, read.getReadCount());
    }

    @Test
    public void listReturnsEmptyPageWhenNoMessages() {
        seed(4, 3, 0, "other", 10, 3);

        MessageListVO result = service.list(session(2), null, new PageQuery(1, 12));

        assertEquals(0L, result.getTotal());
        assertEquals(0, result.getTotalPages());
        assertTrue(result.getList().isEmpty());
        assertFalse(result.isHasPrevious());
        assertFalse(result.isHasNext());
        assertEquals(0L, result.getUnreadCount());
        assertEquals(0L, result.getReadCount());
    }

    @Test
    public void listRejectsInvalidReadFilterAndMissingLogin() {
        expectBusinessError(() -> service.list(session(2), 2, new PageQuery(1, 12)), ResultCode.PARAM_ERROR);
        expectBusinessError(() -> service.list(session(2), -1, new PageQuery(1, 12)), ResultCode.PARAM_ERROR);
        expectBusinessError(() -> service.list(null, null, new PageQuery(1, 12)), ResultCode.UNAUTHORIZED);
        expectBusinessError(() -> service.list(session(null), null, new PageQuery(1, 12)), ResultCode.UNAUTHORIZED);
    }

    @Test
    public void unreadCountOnlyCountsCurrentUsersUnreadMessages() {
        seed(1, 2, 0, "a", 10, 0);
        seed(2, 2, 1, "b", 10, 1);
        seed(3, 2, 0, "c", 10, 2);
        seed(4, 3, 0, "d", 10, 3);

        MessageUnreadVO result = service.unreadCount(session(2));

        assertEquals(2L, result.getUnreadCount());
        assertEquals(Integer.valueOf(2), mapper.lastUserId);
        assertEquals(Integer.valueOf(0), mapper.lastIsRead);
        expectBusinessError(() -> service.unreadCount(session(null)), ResultCode.UNAUTHORIZED);
    }

    @Test
    public void markReadOnlyUpdatesCurrentUsersUnreadMessagesAndDeduplicatesIds() {
        seed(1, 2, 0, "mine unread", 10, 0);
        seed(2, 2, 0, "mine unread too", 10, 1);
        seed(3, 3, 0, "other user", 10, 2);
        seed(4, 2, 1, "mine already read", 10, 3);

        MessageReadVO result = service.markRead(session(2), Arrays.asList(1, 1, 3, 4, 999));

        assertEquals(1, result.getUpdated());
        assertEquals(4, result.getRequested());
        assertEquals(Integer.valueOf(1), message(1).getIsRead());
        assertEquals(Integer.valueOf(0), message(2).getIsRead());
        assertEquals(Integer.valueOf(0), message(3).getIsRead());
        assertEquals(Integer.valueOf(1), message(4).getIsRead());
        assertEquals(Integer.valueOf(2), mapper.lastUserId);
        assertEquals(1L, service.unreadCount(session(2)).getUnreadCount());
        assertEquals(1L, service.unreadCount(session(3)).getUnreadCount());
    }

    @Test
    public void markReadCannotTouchAnotherUsersMessages() {
        seed(3, 3, 0, "other user", 10, 0);

        MessageReadVO result = service.markRead(session(2), Collections.singletonList(3));

        assertEquals(0, result.getUpdated());
        assertEquals(1, result.getRequested());
        assertEquals(Integer.valueOf(0), message(3).getIsRead());
        assertEquals(1L, service.unreadCount(session(3)).getUnreadCount());
    }

    @Test
    public void markReadRejectsMissingEmptyInvalidOrOversizedIds() {
        seed(1, 2, 0, "mine", 10, 0);
        expectBusinessError(() -> service.markRead(session(2), null), ResultCode.PARAM_ERROR);
        expectBusinessError(() -> service.markRead(session(2), Collections.emptyList()), ResultCode.PARAM_ERROR);
        expectBusinessError(() -> service.markRead(session(2), Arrays.asList(1, null)), ResultCode.PARAM_ERROR);
        expectBusinessError(() -> service.markRead(session(2), Arrays.asList(1, 0)), ResultCode.PARAM_ERROR);
        expectBusinessError(() -> service.markRead(session(2), Arrays.asList(1, -7)), ResultCode.PARAM_ERROR);
        List<Integer> oversized = IntStream.rangeClosed(1, 201).boxed().collect(Collectors.toList());
        expectBusinessError(() -> service.markRead(session(2), oversized), ResultCode.PARAM_ERROR);
        expectBusinessError(() -> service.markRead(null, Collections.singletonList(1)), ResultCode.UNAUTHORIZED);
        expectBusinessError(() -> service.markRead(session(null), Collections.singletonList(1)), ResultCode.UNAUTHORIZED);
        assertEquals(Integer.valueOf(0), message(1).getIsRead());
    }

    private void seed(int id, int userId, int isRead, String content, int hour, int minute) {
        Message message = new Message();
        message.setId(id);
        message.setUserId(userId);
        message.setTemplateCode("模板");
        message.setContent(content);
        message.setBizNo("BIZ-" + id);
        message.setIsRead(isRead);
        message.setCreatedAt(LocalDateTime.of(2026, 12, 19, hour, minute, 0));
        mapper.messages.add(message);
    }

    private Message message(int id) {
        return mapper.messages.stream().filter(m -> m.getId() == id).findFirst().orElseThrow(AssertionError::new);
    }

    private static void expectBusinessError(Runnable action, ResultCode expectedCode) {
        try {
            action.run();
            fail("expected BusinessException " + expectedCode);
        } catch (BusinessException exception) {
            assertEquals(expectedCode.getCode(), exception.getCode());
        }
    }

    private static HttpSession session(Integer userId) {
        return (HttpSession) Proxy.newProxyInstance(
                HttpSession.class.getClassLoader(),
                new Class<?>[]{HttpSession.class},
                (proxy, method, args) -> {
                    if ("getAttribute".equals(method.getName())) {
                        return SessionKeys.USER_ID.equals(args[0]) ? userId : null;
                    }
                    if ("toString".equals(method.getName())) {
                        return "FakeHttpSession";
                    }
                    return null;
                });
    }

    /**
     * 模拟 MessageMapper.xml 的访问边界：查询/更新都带 user_id，列表按时间倒序并分页。
     * 真实 WHERE user_id=? 见 MessageMapper.xml。
     */
    private static final class InMemoryMessageMapper implements MessageMapper {

        private final List<Message> messages = new ArrayList<>();
        private Integer lastUserId;
        private Integer lastIsRead;
        private long lastOffset;
        private int lastPageSize;

        @Override
        public int insert(Message message) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Message selectTemplateByCode(String templateCode) {
            throw new UnsupportedOperationException();
        }

        @Override
        public long countByUserId(Integer userId, Integer isRead) {
            lastUserId = userId;
            lastIsRead = isRead;
            return messages.stream()
                    .filter(m -> userId.equals(m.getUserId()))
                    .filter(m -> isRead == null || isRead.equals(m.getIsRead()))
                    .count();
        }

        @Override
        public List<Message> selectPageByUserId(Integer userId, Integer isRead, long offset, int pageSize) {
            lastUserId = userId;
            lastIsRead = isRead;
            lastOffset = offset;
            lastPageSize = pageSize;
            List<Message> filtered = messages.stream()
                    .filter(m -> userId.equals(m.getUserId()))
                    .filter(m -> isRead == null || isRead.equals(m.getIsRead()))
                    .sorted(Comparator.comparing(Message::getCreatedAt).reversed().thenComparing(Message::getId, Comparator.reverseOrder()))
                    .collect(Collectors.toList());
            int from = (int) Math.min(offset, filtered.size());
            int to = Math.min(from + pageSize, filtered.size());
            return new ArrayList<>(filtered.subList(from, to));
        }

        @Override
        public int markReadByIds(Integer userId, List<Integer> ids) {
            lastUserId = userId;
            int updated = 0;
            for (Message message : messages) {
                if (userId.equals(message.getUserId()) && ids.contains(message.getId())
                        && Integer.valueOf(0).equals(message.getIsRead())) {
                    message.setIsRead(1);
                    updated++;
                }
            }
            return updated;
        }
    }
}
