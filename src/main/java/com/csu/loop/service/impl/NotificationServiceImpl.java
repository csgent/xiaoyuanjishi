package com.csu.loop.service.impl;

import com.csu.loop.mapper.MessageMapper;
import com.csu.loop.po.Message;
import com.csu.loop.service.NotificationService;
import java.util.HashMap;
import java.util.Map;
import org.springframework.stereotype.Service;

/**
 * 站内消息通知实现：读取模板、替换变量、写入消息表。
 */
@Service
public class NotificationServiceImpl implements NotificationService {

    private static final int CONTENT_MAX_LENGTH = 500;

    private static final Map<String, String> FALLBACK_TEMPLATES = new HashMap<>();

    static {
        FALLBACK_TEMPLATES.put("ORDER_DONE",
                "流转单 {orderNo} 已完成，感谢使用校园闲置互助平台。");
        FALLBACK_TEMPLATES.put("ORDER_BREACH",
                "流转单 {orderNo} 因 {reason} 被判定违约，已扣减诚信积分。");
    }

    private final MessageMapper messageMapper;

    public NotificationServiceImpl(MessageMapper messageMapper) {
        this.messageMapper = messageMapper;
    }

    @Override
    public void send(Integer userId, String templateCode, String bizNo, Map<String, String> variables) {
        if (userId == null || templateCode == null || templateCode.trim().isEmpty()) {
            return;
        }
        String code = templateCode.trim();
        Message template = messageMapper.selectTemplateByCode(code);
        String pattern = template == null || template.getContent() == null
                ? FALLBACK_TEMPLATES.get(code) : template.getContent();
        if (pattern == null) {
            return;
        }
        String content = render(pattern, variables);
        if (content.isEmpty()) {
            return;
        }
        Message message = new Message();
        message.setUserId(userId);
        message.setTemplateCode(code);
        message.setBizNo(bizNo);
        message.setIsRead(0);
        message.setContent(content.length() <= CONTENT_MAX_LENGTH
                ? content : content.substring(0, CONTENT_MAX_LENGTH));
        messageMapper.insert(message);
    }

    private String render(String pattern, Map<String, String> variables) {
        String content = pattern;
        if (variables != null) {
            for (Map.Entry<String, String> entry : variables.entrySet()) {
                String value = entry.getValue() == null ? "" : entry.getValue();
                content = content.replace("{" + entry.getKey() + "}", value);
            }
        }
        return content.trim();
    }
}