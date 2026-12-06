package com.csu.loop.po;

import java.time.LocalDateTime;

/**
 * 对应表 t_skill 的实体。
 */
public class Skill {

    /** 主键。 */
    private Integer id;
    /** 发布人id。 */
    private Integer userId;
    /** 我能提供的技能标签。 */
    private String offerTags;
    /** 我需要的技能标签。 */
    private String needTags;
    /** 交换渠道。 */
    private String channels;
    /** 状态。 */
    private Integer status;
    /** 发布时间。 */
    private LocalDateTime createdAt;
    /** 更新时间。 */
    private LocalDateTime updatedAt;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Integer getUserId() {
        return userId;
    }

    public void setUserId(Integer userId) {
        this.userId = userId;
    }

    public String getOfferTags() {
        return offerTags;
    }

    public void setOfferTags(String offerTags) {
        this.offerTags = offerTags;
    }

    public String getNeedTags() {
        return needTags;
    }

    public void setNeedTags(String needTags) {
        this.needTags = needTags;
    }

    public String getChannels() {
        return channels;
    }

    public void setChannels(String channels) {
        this.channels = channels;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
