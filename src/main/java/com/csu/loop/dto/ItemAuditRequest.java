package com.csu.loop.dto;

/**
 * 管理员物品审核请求。
 */
public class ItemAuditRequest {

    private Boolean approved;

    public Boolean getApproved() {
        return approved;
    }

    public void setApproved(Boolean approved) {
        this.approved = approved;
    }
}
