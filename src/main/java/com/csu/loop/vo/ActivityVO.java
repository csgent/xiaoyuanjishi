package com.csu.loop.vo;

import com.csu.loop.common.ActivityStatus;
import com.csu.loop.po.Activity;
import java.time.format.DateTimeFormatter;

/**
 * 活动列表项，remaining 是可供展示的剩余名额。
 */
public class ActivityVO {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private Integer id;
    private String title;
    private String description;
    private Integer clubId;
    private String startAt;
    private String endAt;
    private String place;
    private Integer quota;
    private Integer joined;
    private Integer remaining;
    private Boolean unlimited;
    private Integer status;
    private String statusText;
    private String createdAt;

    /**
     * 将活动实体转换为接口展示对象；名额计算口径集中在这里。
     */
    public static ActivityVO from(Activity activity) {
        ActivityVO vo = new ActivityVO();
        copy(activity, vo);
        if (vo.getQuota() == null) {
            vo.setQuota(0);
        }
        if (vo.getJoined() == null) {
            vo.setJoined(0);
        }
        boolean unlimited = vo.getQuota() <= 0;
        vo.setUnlimited(unlimited);
        vo.setRemaining(unlimited ? null : Math.max(0, vo.getQuota() - vo.getJoined()));
        return vo;
    }

    protected static void copy(Activity activity, ActivityVO vo) {
        vo.setId(activity.getId());
        vo.setTitle(activity.getTitle());
        vo.setDescription(activity.getDescription());
        vo.setClubId(activity.getClubId());
        vo.setStartAt(activity.getStartAt() == null ? null : activity.getStartAt().format(DATE_TIME));
        vo.setEndAt(activity.getEndAt() == null ? null : activity.getEndAt().format(DATE_TIME));
        vo.setPlace(activity.getPlace());
        vo.setQuota(activity.getQuota());
        vo.setJoined(activity.getJoined());
        vo.setStatus(activity.getStatus());
        vo.setStatusText(ActivityStatus.text(activity.getStatus()));
        vo.setCreatedAt(activity.getCreatedAt() == null ? null : activity.getCreatedAt().format(DATE_TIME));
    }

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Integer getClubId() { return clubId; }
    public void setClubId(Integer clubId) { this.clubId = clubId; }
    public String getStartAt() { return startAt; }
    public void setStartAt(String startAt) { this.startAt = startAt; }
    public String getEndAt() { return endAt; }
    public void setEndAt(String endAt) { this.endAt = endAt; }
    public String getPlace() { return place; }
    public void setPlace(String place) { this.place = place; }
    public Integer getQuota() { return quota; }
    public void setQuota(Integer quota) { this.quota = quota; }
    public Integer getJoined() { return joined; }
    public void setJoined(Integer joined) { this.joined = joined; }
    public Integer getRemaining() { return remaining; }
    public void setRemaining(Integer remaining) { this.remaining = remaining; }
    public Boolean getUnlimited() { return unlimited; }
    public void setUnlimited(Boolean unlimited) { this.unlimited = unlimited; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public String getStatusText() { return statusText; }
    public void setStatusText(String statusText) { this.statusText = statusText; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
