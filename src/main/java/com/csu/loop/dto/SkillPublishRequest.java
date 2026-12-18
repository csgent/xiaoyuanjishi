package com.csu.loop.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.AssertTrue;

/**
 * API-15 发布技能请求体。
 *
 * <p>三组字段均为逗号分隔字符串：offerTags 可提供技能、needTags 期望技能，
 * 两组不可同时为空；channels 为可选联系渠道。</p>
 */
public class SkillPublishRequest {

    @JsonAlias({"offer_tags"})
    private String offerTags;

    @JsonAlias({"need_tags"})
    private String needTags;

    private String channels;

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

    @AssertTrue(message = "可提供技能与期望技能不能同时为空")
    public boolean isTagGroupPresent() {
        return (offerTags != null && !offerTags.trim().isEmpty())
                || (needTags != null && !needTags.trim().isEmpty());
    }
}
