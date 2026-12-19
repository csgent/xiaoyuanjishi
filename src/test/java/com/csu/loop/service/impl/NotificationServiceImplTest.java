package com.csu.loop.service.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.csu.loop.mapper.MessageMapper;
import com.csu.loop.po.Message;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

/**
 * NotificationService 发送行为测试：模板只从 t_message 模板区读取，投递失败只告警不抛出。
 */
public class NotificationServiceImplTest {

    @Test
    public void sendRendersTemplateAndWritesUnreadMessage() {
        FakeMessageMapper mapper = new FakeMessageMapper();
        mapper.template = template("ORDER_CONFIRMED", "流转单 {orderNo} 已确认，请与对方协商面交时间。");
        NotificationServiceImpl service = service(mapper);

        Map<String, String> variables = new HashMap<>();
        variables.put("orderNo", "EX001");
        service.send(7, " ORDER_CONFIRMED ", "EX001", variables);

        assertEquals(1, mapper.inserted.size());
        Message saved = mapper.inserted.get(0);
        assertEquals(Integer.valueOf(7), saved.getUserId());
        assertEquals("ORDER_CONFIRMED", saved.getTemplateCode());
        assertEquals("EX001", saved.getBizNo());
        assertEquals(Integer.valueOf(0), saved.getIsRead());
        assertEquals("流转单 EX001 已确认，请与对方协商面交时间。", saved.getContent());
        assertEquals(Collections.singletonList("ORDER_CONFIRMED"), mapper.templateLookups);
    }

    @Test
    public void sendWithConfiguredOrderDoneTemplateWritesRenderedContent() {
        FakeMessageMapper mapper = new FakeMessageMapper();
        mapper.template = template("ORDER_DONE", "流转单 {orderNo} 已完成，感谢使用校园闲置互助平台。");
        NotificationServiceImpl service = service(mapper);

        service.send(8, "ORDER_DONE", "TX002", Collections.singletonMap("orderNo", "TX002"));

        assertEquals(1, mapper.inserted.size());
        assertEquals("流转单 TX002 已完成，感谢使用校园闲置互助平台。",
                mapper.inserted.get(0).getContent());
    }

    @Test
    public void sendTruncatesRenderedContentToFiveHundredCharacters() {
        FakeMessageMapper mapper = new FakeMessageMapper();
        StringBuilder pattern = new StringBuilder();
        for (int i = 0; i < 520; i++) {
            pattern.append('a');
        }
        mapper.template = template("ORDER_CONFIRMED", pattern.toString());
        NotificationServiceImpl service = service(mapper);

        service.send(7, "ORDER_CONFIRMED", "EX003", Collections.emptyMap());

        assertEquals(1, mapper.inserted.size());
        assertEquals(500, mapper.inserted.get(0).getContent().length());
    }

    @Test
    public void missingTemplateCodeSkipsWriteWithoutHardcodedFallback() {
        FakeMessageMapper mapper = new FakeMessageMapper();
        NotificationServiceImpl service = service(mapper);

        service.send(7, "ORDER_DONE", "EX004", Collections.singletonMap("orderNo", "EX004"));
        service.send(7, "ORDER_BREACH", "EX005",
                Collections.singletonMap("orderNo", "EX005"));
        service.send(7, "NOT_EXIST", "EX006", Collections.emptyMap());

        assertTrue(mapper.inserted.isEmpty());
        assertEquals(3, mapper.templateLookups.size());
        assertEquals("ORDER_DONE", mapper.templateLookups.get(0));
        assertEquals("NOT_EXIST", mapper.templateLookups.get(2));
    }

    @Test
    public void blankTemplateContentSkipsWrite() {
        FakeMessageMapper mapper = new FakeMessageMapper();
        mapper.template = template("ORDER_CONFIRMED", "   ");
        NotificationServiceImpl service = service(mapper);

        service.send(7, "ORDER_CONFIRMED", "EX007", Collections.emptyMap());

        assertTrue(mapper.inserted.isEmpty());
    }

    @Test
    public void blankTemplateCodeSkipsLookupAndWrite() {
        FakeMessageMapper mapper = new FakeMessageMapper();
        NotificationServiceImpl service = service(mapper);

        service.send(7, "  ", "EX008", Collections.emptyMap());
        service.send(7, null, "EX009", Collections.emptyMap());

        assertTrue(mapper.templateLookups.isEmpty());
        assertTrue(mapper.inserted.isEmpty());
    }

    @Test
    public void sendSwallowsDeliveryFailureSoMainBusinessIsUnaffected() {
        FakeMessageMapper mapper = new FakeMessageMapper();
        mapper.template = template("ORDER_CONFIRMED", "流转单 {orderNo} 已确认。");
        mapper.failInsert = true;
        NotificationServiceImpl service = service(mapper);

        service.send(7, "ORDER_CONFIRMED", "EX010", Collections.emptyMap());

        assertTrue(mapper.inserted.isEmpty());
    }

    private static NotificationServiceImpl service(FakeMessageMapper mapper) {
        return new NotificationServiceImpl(mapper, new NotificationDeliveryServiceImpl(mapper));
    }

    private static Message template(String code, String content) {
        Message message = new Message();
        message.setUserId(0);
        message.setTemplateCode(code);
        message.setContent(content);
        message.setBizNo("TEMPLATE");
        message.setIsRead(1);
        message.setCreatedAt(LocalDateTime.now());
        return message;
    }

    private static final class FakeMessageMapper implements MessageMapper {

        private final List<Message> inserted = new ArrayList<>();
        private final List<String> templateLookups = new ArrayList<>();
        private Message template;
        private boolean failInsert;

        @Override
        public int insert(Message message) {
            if (failInsert) {
                throw new IllegalStateException("insert failed");
            }
            message.setId(inserted.size() + 1);
            inserted.add(message);
            return 1;
        }

        @Override
        public Message selectTemplateByCode(String templateCode) {
            templateLookups.add(templateCode);
            return template != null && templateCode.equals(template.getTemplateCode()) ? template : null;
        }

        @Override
        public long countByUserId(Integer userId, Integer isRead) {
            return 0;
        }

        @Override
        public List<Message> selectPageByUserId(Integer userId, Integer isRead, long offset, int pageSize) {
            return Collections.emptyList();
        }

        @Override
        public int markReadByIds(Integer userId, List<Integer> ids) {
            return 0;
        }
    }
}
