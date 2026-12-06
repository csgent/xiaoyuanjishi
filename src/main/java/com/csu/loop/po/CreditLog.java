package com.csu.loop.po;

import java.time.LocalDateTime;

/**
 * 对应表 t_credit_log 的实体。
 */
public class CreditLog {

    /** 主键。 */
    private Long id;
    /** 用户id。 */
    private Integer userId;
    /** 变动值。 */
    private Integer changeValue;
    /** 变动后积分。 */
    private Integer afterValue;
    /** 规则编码。 */
    private String ruleCode;
    /** 关联业务单号。 */
    private String bizNo;
    /** 变动说明。 */
    private String remark;
    /** 发生时间。 */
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

    public Integer getChangeValue() {
        return changeValue;
    }

    public void setChangeValue(Integer changeValue) {
        this.changeValue = changeValue;
    }

    public Integer getAfterValue() {
        return afterValue;
    }

    public void setAfterValue(Integer afterValue) {
        this.afterValue = afterValue;
    }

    public String getRuleCode() {
        return ruleCode;
    }

    public void setRuleCode(String ruleCode) {
        this.ruleCode = ruleCode;
    }

    public String getBizNo() {
        return bizNo;
    }

    public void setBizNo(String bizNo) {
        this.bizNo = bizNo;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
