package com.csu.loop.po;

import java.time.LocalDateTime;

/**
 * 对应表 t_oper_log 的实体。
 */
public class OperLog {

    /** 主键。 */
    private Long id;
    /** 操作人id。 */
    private Integer userId;
    /** 操作人账号。 */
    private String userName;
    /** 操作人角色。 */
    private String role;
    /** 操作类型。 */
    private String operType;
    /** 操作描述。 */
    private String operDesc;
    /** 客户端ip。 */
    private String clientIp;
    /** 操作时间。 */
    private LocalDateTime createdAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Integer getUserId() {
        return userId;
    }

    public void setUserId(Integer userId) {
        this.userId = userId;
    }

    public String getUserName() {
        return userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getOperType() {
        return operType;
    }

    public void setOperType(String operType) {
        this.operType = operType;
    }

    public String getOperDesc() {
        return operDesc;
    }

    public void setOperDesc(String operDesc) {
        this.operDesc = operDesc;
    }

    public String getClientIp() {
        return clientIp;
    }

    public void setClientIp(String clientIp) {
        this.clientIp = clientIp;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
