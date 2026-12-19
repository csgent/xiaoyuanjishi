package com.csu.loop.vo;

/**
 * API-27 积分摘要。等级与发布权限均由当前信用分实时计算。
 */
public class CreditSummaryVO {

    private Integer userId;
    private Integer creditScore;
    private String level;
    private boolean canPublish;
    private boolean publishAllowed;
    private Integer publishThreshold;

    public Integer getUserId() {
        return userId;
    }

    public void setUserId(Integer userId) {
        this.userId = userId;
    }

    public Integer getCreditScore() {
        return creditScore;
    }

    public void setCreditScore(Integer creditScore) {
        this.creditScore = creditScore;
    }

    public String getLevel() {
        return level;
    }

    public void setLevel(String level) {
        this.level = level;
    }

    public boolean isCanPublish() {
        return canPublish;
    }

    public void setCanPublish(boolean canPublish) {
        this.canPublish = canPublish;
    }

    public boolean isPublishAllowed() {
        return publishAllowed;
    }

    public void setPublishAllowed(boolean publishAllowed) {
        this.publishAllowed = publishAllowed;
    }

    public Integer getPublishThreshold() {
        return publishThreshold;
    }

    public void setPublishThreshold(Integer publishThreshold) {
        this.publishThreshold = publishThreshold;
    }
}
