package com.csu.loop.service;

import com.csu.loop.po.Message;

/**
 * 站内消息独立事务投递服务：供通知服务在业务事务提交后写入消息。
 */
public interface NotificationDeliveryService {

    /**
     * 在独立事务中写入一条站内消息；命中唯一键时由数据库静默跳过。
     *
     * @param message 已渲染完成的消息
     */
    void deliver(Message message);
}
