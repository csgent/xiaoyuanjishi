package com.csu.loop.service;

import java.util.Map;

/**
 * 站内消息通知服务。
 *
 * <p>按模板编码渲染正文后写入 t_message；模板缺失时使用内置兜底文案，
 * 通知失败不应阻断主业务流程，由调用方决定是否忽略异常。</p>
 */
public interface NotificationService {

    /**
     * 给指定用户发送一条站内消息。
     *
     * @param userId       接收人id
     * @param templateCode 模板编码
     * @param bizNo        关联业务单号
     * @param variables    模板变量
     */
    void send(Integer userId, String templateCode, String bizNo, Map<String, String> variables);
}