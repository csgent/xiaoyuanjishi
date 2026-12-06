package com.csu.loop.po;

import java.time.LocalDateTime;

/**
 * 对应表 t_message 的实体。
 */
public class Message {

    /** 主键。 */
    private Integer id;
    /** 接收人id。 */
    private Integer userId;
    /** 模板编码。 */
    private String templateCode;
    /** 消息正文。 */
    private String content;
    /** 关联业务单号。 */
    private String bizNo;
    /** 是否已读。 */
    private Integer isRead;
    /** 生成时间。 */
    private LocalDateTime createdAt;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Integer getUserId() {
        return userId;
    }

    public void setUserId(Integer userId) {
        this.userId = userId;
    }

    public String getTemplateCode() {
        return templateCode;
    }

    public void setTemplateCode(String templateCode) {
        this.templateCode = templateCode;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getBizNo() {
        return bizNo;
    }

    public void setBizNo(String bizNo) {
        this.bizNo = bizNo;
    }

    public Integer getIsRead() {
        return isRead;
    }

    public void setIsRead(Integer isRead) {
        this.isRead = isRead;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
