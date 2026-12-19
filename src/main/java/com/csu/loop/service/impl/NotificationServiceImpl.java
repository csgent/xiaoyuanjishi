package com.csu.loop.service.impl;

import com.csu.loop.mapper.MessageMapper;
import com.csu.loop.po.Message;
import com.csu.loop.service.NotificationDeliveryService;
import com.csu.loop.service.NotificationService;
import java.util.Map;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 站内消息通知实现：读取模板、替换变量，在业务事务提交后写入消息表。
 *
 * <p>发送属于主业务的旁路副作用：模板缺失、渲染异常或落库失败都只记录告警，
 * 不影响主业务；有事务上下文时注册 afterCommit 回调，通过
 * {@link NotificationDeliveryService} 的独立事务落库，避免消息随原事务回滚。</p>
 */
@Service
public class NotificationServiceImpl implements NotificationService {

    private static final Log LOG = LogFactory.getLog(NotificationServiceImpl.class);
    private static final int CONTENT_MAX_LENGTH = 500;

    private final MessageMapper messageMapper;
    private final NotificationDeliveryService notificationDeliveryService;

    public NotificationServiceImpl(MessageMapper messageMapper,
                                   NotificationDeliveryService notificationDeliveryService) {
        this.messageMapper = messageMapper;
        this.notificationDeliveryService = notificationDeliveryService;
    }

    @Override
    public void send(Integer userId, String templateCode, String bizNo, Map<String, String> variables) {
        try {
            Message message = buildMessage(userId, templateCode, bizNo, variables);
            if (message == null) {
                return;
            }
            if (TransactionSynchronizationManager.isSynchronizationActive()
                    && TransactionSynchronizationManager.isActualTransactionActive()) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        deliverQuietly(message);
                    }
                });
                return;
            }
            deliverQuietly(message);
        } catch (Throwable error) {
            LOG.warn("站内消息发送失败（不影响主业务），templateCode=" + templateCode
                    + ", bizNo=" + bizNo, error);
        }
    }

    private Message buildMessage(Integer userId, String templateCode, String bizNo,
                                 Map<String, String> variables) {
        if (userId == null || templateCode == null || templateCode.trim().isEmpty()) {
            return null;
        }
        String code = templateCode.trim();
        Message template = messageMapper.selectTemplateByCode(code);
        if (template == null || template.getContent() == null || template.getContent().trim().isEmpty()) {
            LOG.warn("站内消息模板不存在或内容为空，templateCode=" + code + ", bizNo=" + bizNo);
            return null;
        }
        String content = render(template.getContent(), variables);
        if (content.isEmpty()) {
            return null;
        }
        Message message = new Message();
        message.setUserId(userId);
        message.setTemplateCode(code);
        message.setBizNo(bizNo);
        message.setIsRead(0);
        message.setContent(content.length() <= CONTENT_MAX_LENGTH
                ? content : content.substring(0, CONTENT_MAX_LENGTH));
        return message;
    }

    private void deliverQuietly(Message message) {
        try {
            notificationDeliveryService.deliver(message);
        } catch (Throwable error) {
            LOG.warn("站内消息落库失败（不影响主业务），templateCode=" + message.getTemplateCode()
                    + ", bizNo=" + message.getBizNo(), error);
        }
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
