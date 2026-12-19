package com.csu.loop.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 管理员单条驳回请求。
 */
public class ItemRejectRequest {

    @NotBlank(message = "驳回理由不能为空")
    @Size(max = 255, message = "驳回理由不能超过255字")
    private String reason;

    /**
     * 驳回目标状态：缺省为 3（下架），仅允许 3 或 4（删除）。
     */
    private Integer targetStatus;

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public Integer getTargetStatus() {
        return targetStatus;
    }

    public void setTargetStatus(Integer targetStatus) {
        this.targetStatus = targetStatus;
    }
}
