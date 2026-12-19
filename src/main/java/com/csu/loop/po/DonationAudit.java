package com.csu.loop.po;

import java.time.LocalDateTime;

/**
 * 捐赠审核事件表 t_donation_audit。
 *
 * <p>审核通过或驳回时在捐赠审核同一事务内写入一条，主键 donation_id 保证一笔申请
 * 只有一条审核事件；审核时间写入后不再变化，看板捐赠量按本表统计。</p>
 */
public class DonationAudit {

    /** 捐赠申请id（t_donation.id） */
    private Integer donationId;
    /** 审核结果：1通过 2驳回 */
    private Integer auditResult;
    /** 审核生效时间（不可变） */
    private LocalDateTime auditTime;

    public Integer getDonationId() {
        return donationId;
    }

    public void setDonationId(Integer donationId) {
        this.donationId = donationId;
    }

    public Integer getAuditResult() {
        return auditResult;
    }

    public void setAuditResult(Integer auditResult) {
        this.auditResult = auditResult;
    }

    public LocalDateTime getAuditTime() {
        return auditTime;
    }

    public void setAuditTime(LocalDateTime auditTime) {
        this.auditTime = auditTime;
    }
}
