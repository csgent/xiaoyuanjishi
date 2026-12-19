package com.csu.loop.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * API-30 提交积分申诉入参。可关联积分流水、规则或业务单号，最终写入操作日志待人工审核。
 */
public class CreditAppealRequest {

    @NotBlank(message = "申诉理由不能为空")
    @Size(max = 200, message = "申诉理由最多200字")
    @JsonAlias({"description", "content"})
    private String reason;

    @Positive(message = "积分流水编号必须为正数")
    @JsonAlias({"logId", "log_id", "creditLogId", "credit_log_id"})
    private Long creditLogId;

    @Size(max = 64, message = "业务单号最多64字")
    @JsonAlias({"biz_no"})
    private String bizNo;

    @Size(max = 32, message = "规则编号最多32字")
    @JsonAlias({"rule_code"})
    private String ruleCode;

    @Size(max = 200, message = "证明材料最多200字")
    @JsonAlias({"proof", "evidenceUrl", "evidence_url"})
    private String evidence;

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public Long getCreditLogId() {
        return creditLogId;
    }

    public void setCreditLogId(Long creditLogId) {
        this.creditLogId = creditLogId;
    }

    public String getBizNo() {
        return bizNo;
    }

    public void setBizNo(String bizNo) {
        this.bizNo = bizNo;
    }

    public String getRuleCode() {
        return ruleCode;
    }

    public void setRuleCode(String ruleCode) {
        this.ruleCode = ruleCode;
    }

    public String getEvidence() {
        return evidence;
    }

    public void setEvidence(String evidence) {
        this.evidence = evidence;
    }
}
