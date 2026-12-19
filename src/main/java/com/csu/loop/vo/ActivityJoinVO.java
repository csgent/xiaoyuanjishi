package com.csu.loop.vo;

/**
 * 活动报名成功后的回执。
 */
public class ActivityJoinVO {

    private Integer activityId;
    private Boolean joined;
    private String message;

    public Integer getActivityId() { return activityId; }
    public void setActivityId(Integer activityId) { this.activityId = activityId; }
    public Boolean getJoined() { return joined; }
    public void setJoined(Boolean joined) { this.joined = joined; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
}
