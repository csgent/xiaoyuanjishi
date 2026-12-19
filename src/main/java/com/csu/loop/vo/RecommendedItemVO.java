package com.csu.loop.vo;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * API-34 首页推荐卡片。
 */
public class RecommendedItemVO {

    private Integer id;
    private String title;
    private String coverUrl;
    private BigDecimal price;
    private String conditionLevel;
    private String tradeMode;
    private String tradeModeLabel;
    private String campus;
    private Integer categoryId;
    private String categoryName;
    private Integer ownerId;
    private String ownerName;
    private String createdAt;
    private String reason;
    private Double score;
    private List<String> matchedTagNames = new ArrayList<>();

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getCoverUrl() {
        return coverUrl;
    }

    public void setCoverUrl(String coverUrl) {
        this.coverUrl = coverUrl;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public String getConditionLevel() {
        return conditionLevel;
    }

    public void setConditionLevel(String conditionLevel) {
        this.conditionLevel = conditionLevel;
    }

    public String getTradeMode() {
        return tradeMode;
    }

    public void setTradeMode(String tradeMode) {
        this.tradeMode = tradeMode;
    }

    public String getTradeModeLabel() {
        return tradeModeLabel;
    }

    public void setTradeModeLabel(String tradeModeLabel) {
        this.tradeModeLabel = tradeModeLabel;
    }

    public String getCampus() {
        return campus;
    }

    public void setCampus(String campus) {
        this.campus = campus;
    }

    public Integer getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(Integer categoryId) {
        this.categoryId = categoryId;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public void setCategoryName(String categoryName) {
        this.categoryName = categoryName;
    }

    public Integer getOwnerId() {
        return ownerId;
    }

    public void setOwnerId(Integer ownerId) {
        this.ownerId = ownerId;
    }

    public String getOwnerName() {
        return ownerName;
    }

    public void setOwnerName(String ownerName) {
        this.ownerName = ownerName;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public Double getScore() {
        return score;
    }

    public void setScore(Double score) {
        this.score = score;
    }

    public List<String> getMatchedTagNames() {
        return matchedTagNames;
    }

    public void setMatchedTagNames(List<String> matchedTagNames) {
        this.matchedTagNames = matchedTagNames;
    }
}
