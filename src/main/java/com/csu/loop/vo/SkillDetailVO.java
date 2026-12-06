package com.csu.loop.vo;

import java.util.List;

/**
 * 技能详情 VO（API-17）。
 *
 * <p>在卡片字段之外补充 canInvite：仅当技能属于他人且当前登录用户存在
 * 可提供技能时为 true，供前端控制「发起邀约」按钮。</p>
 */
public class SkillDetailVO {

    private Integer id;
    private Integer publisherId;
    private String publisherName;
    private List<String> offerTags;
    private List<String> needTags;
    private List<String> channels;
    private Integer matchLevel;
    private String matchLabel;
    private Boolean canInvite;
    private String createdAt;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Integer getPublisherId() {
        return publisherId;
    }

    public void setPublisherId(Integer publisherId) {
        this.publisherId = publisherId;
    }

    public String getPublisherName() {
        return publisherName;
    }

    public void setPublisherName(String publisherName) {
        this.publisherName = publisherName;
    }

    public List<String> getOfferTags() {
        return offerTags;
    }

    public void setOfferTags(List<String> offerTags) {
        this.offerTags = offerTags;
    }

    public List<String> getNeedTags() {
        return needTags;
    }

    public void setNeedTags(List<String> needTags) {
        this.needTags = needTags;
    }

    public List<String> getChannels() {
        return channels;
    }

    public void setChannels(List<String> channels) {
        this.channels = channels;
    }

    public Integer getMatchLevel() {
        return matchLevel;
    }

    public void setMatchLevel(Integer matchLevel) {
        this.matchLevel = matchLevel;
    }

    public String getMatchLabel() {
        return matchLabel;
    }

    public void setMatchLabel(String matchLabel) {
        this.matchLabel = matchLabel;
    }

    public Boolean getCanInvite() {
        return canInvite;
    }

    public void setCanInvite(Boolean canInvite) {
        this.canInvite = canInvite;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }
}
