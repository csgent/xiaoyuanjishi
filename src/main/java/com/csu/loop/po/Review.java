package com.csu.loop.po;

import java.time.LocalDateTime;

/**
 * 对应表 t_review 的实体。
 */
public class Review {

    /** 主键。 */
    private Integer id;
    /** 流转单id。 */
    private Integer orderId;
    /** 评价人id。 */
    private Integer fromUserId;
    /** 被评价人id。 */
    private Integer toUserId;
    /** 评分。 */
    private Integer score;
    /** 评价内容。 */
    private String content;
    /** 评价标签。 */
    private String tags;
    /** 是否匿名。 */
    private Integer isAnonymous;
    /** 评价时间。 */
    private LocalDateTime createdAt;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Integer getOrderId() {
        return orderId;
    }

    public void setOrderId(Integer orderId) {
        this.orderId = orderId;
    }

    public Integer getFromUserId() {
        return fromUserId;
    }

    public void setFromUserId(Integer fromUserId) {
        this.fromUserId = fromUserId;
    }

    public Integer getToUserId() {
        return toUserId;
    }

    public void setToUserId(Integer toUserId) {
        this.toUserId = toUserId;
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

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
