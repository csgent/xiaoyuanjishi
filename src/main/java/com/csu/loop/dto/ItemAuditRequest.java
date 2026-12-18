package com.csu.loop.dto;

import jakarta.validation.constraints.NotNull;

/**
 * 管理员物品审核请求。
 */
public class ItemAuditRequest {

    @NotNull(message = "审核结果不能为空")
    private Boolean approved;

    public Boolean getApproved() {
        return approved;
    }

    public void setApproved(Boolean approved) {
        this.approved = approved;
    }
}
