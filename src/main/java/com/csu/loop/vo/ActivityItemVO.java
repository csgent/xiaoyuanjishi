package com.csu.loop.vo;

/**
 * 活动详情中的物品流条目，在卡片字段之外带活动标识。
 */
public class ActivityItemVO extends ItemCardVO {

    private Integer activityId;
    private String activityTitle;

    public Integer getActivityId() { return activityId; }
    public void setActivityId(Integer activityId) { this.activityId = activityId; }
    public String getActivityTitle() { return activityTitle; }
    public void setActivityTitle(String activityTitle) { this.activityTitle = activityTitle; }
}
