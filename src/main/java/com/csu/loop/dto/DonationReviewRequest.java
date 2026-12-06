package com.csu.loop.dto;

import com.fasterxml.jackson.annotation.JsonAlias;

/**
 * 社团审核捐赠申请的请求体（API-25）。
 *
 * <p>{@code approved} 与 {@code status} 二选一：approved=true 等价于 status=1（通过），
 * approved=false 等价于 status=2（驳回）；两者同时提供时必须一致。</p>
 */
public class DonationReviewRequest {

    private Boolean approved;

    private Integer status;

    private String purpose;

    @JsonAlias({"reject_reason", "rejectReason"})
    private String rejectReason;

    public Boolean getApproved() {
        return approved;
    }

    public void setApproved(Boolean approved) {
        this.approved = approved;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public String getPurpose() {
        return purpose;
    }

    public void setPurpose(String purpose) {
        this.purpose = purpose;
    }

    public String getRejectReason() {
        return rejectReason;
    }

    public void setRejectReason(String rejectReason) {
        this.rejectReason = rejectReason;
    }
}
