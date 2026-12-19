package com.csu.loop.service;

import java.util.Map;

/**
 * 站内消息通知服务。
 *
 * <p>按模板编码渲染正文后在业务事务提交后写入 t_message；模板只从模板区读取。
 * 模板缺失、渲染失败或落库异常只记录告警并跳过发送，不能影响主业务。
 * 同一接收人、模板与业务单号由唯一键去重。</p>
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
