package com.csu.loop.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/**
 * API-29 提交评价入参。orderId 也可在路径中给出；score 缺省为 5 星。
 */
public class ReviewRequest {

    @JsonAlias({"order_id", "orderNo", "order_no"})
    private Integer orderId;

    @Min(value = 1, message = "评分必须在1到5之间")
    @Max(value = 5, message = "评分必须在1到5之间")
    private Integer score;

    @Size(max = 500, message = "评价内容最多500字")
    private String content;

    @Size(max = 255, message = "评价标签最多255字")
    private String tags;

    @Min(value = 0, message = "匿名标识只能为0或1")
    @Max(value = 1, message = "匿名标识只能为0或1")
    @JsonAlias({"is_anonymous", "anonymous"})
    private Integer isAnonymous;

    public Integer getOrderId() {
        return orderId;
    }

    public void setOrderId(Integer orderId) {
        this.orderId = orderId;
    }

    public Integer getScore() {
        return score;
    }

    public void setScore(Integer score) {
        this.score = score;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getTags() {
        return tags;
    }

    public void setTags(String tags) {
        this.tags = tags;
    }

    public Integer getIsAnonymous() {
        return isAnonymous;
    }

    public void setIsAnonymous(Integer isAnonymous) {
        this.isAnonymous = isAnonymous;
    }
}
