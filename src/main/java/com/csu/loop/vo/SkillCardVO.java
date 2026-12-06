package com.csu.loop.vo;

import java.util.List;

/**
 * 技能大厅卡片 VO（API-16 列表元素）。
 *
 * <p>matchLevel 为查询时实时计算的匹配度：2=双向匹配、1=单向匹配、0=无匹配；
 * matchLabel 为角标文案，仅匹配度大于 0 时非空。匹配度不落库，标签一改立即生效。</p>
 */
public class SkillCardVO {

    private Integer id;
    private Integer publisherId;
    private String publisherName;
    private List<String> offerTags;
    private List<String> needTags;
    private List<String> channels;
    private Integer matchLevel;
    private String matchLabel;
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

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }
}
