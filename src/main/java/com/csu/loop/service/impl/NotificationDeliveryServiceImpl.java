package com.csu.loop.service.impl;

import com.csu.loop.mapper.MessageMapper;
import com.csu.loop.po.Message;
import com.csu.loop.service.NotificationDeliveryService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 站内消息投递实现：新开独立事务写库，确保业务事务提交后仍能提交消息。
 */
@Service
public class NotificationDeliveryServiceImpl implements NotificationDeliveryService {

    private final MessageMapper messageMapper;

    public NotificationDeliveryServiceImpl(MessageMapper messageMapper) {
        this.messageMapper = messageMapper;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void deliver(Message message) {
        messageMapper.insert(message);
    }
}
