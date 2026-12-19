package com.csu.loop.vo;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 我的物品列表项。
 */
public class MyItemVO {

    private Integer id;
    private String title;
    private Integer categoryId;
    private String categoryName;
    private String conditionLevel;
    private String tradeMode;
    private String expectItem;
    private BigDecimal price;
    private String campus;
    private Integer status;
    private String createdAt;
    private String coverUrl;
    private List<String> images = new ArrayList<>();
    /** 发布人信用分，仅待审核列表返回。 */
    private Integer publisherCreditScore;
    /** 发布人历史违规次数（负向信用流水条数），仅待审核列表返回。 */
    private Integer violationCount;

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

    public String getExpectItem() {
        return expectItem;
    }

    public void setExpectItem(String expectItem) {
        this.expectItem = expectItem;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public String getCampus() {
        return campus;
    }

    public void setCampus(String campus) {
        this.campus = campus;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }

    public String getCoverUrl() {
        return coverUrl;
    }

    public void setCoverUrl(String coverUrl) {
        this.coverUrl = coverUrl;
    }

    public List<String> getImages() {
        return images;
    }

    public void setImages(List<String> images) {
        this.images = images == null ? new ArrayList<>() : images;
    }

    public Integer getPublisherCreditScore() {
        return publisherCreditScore;
    }

    public void setPublisherCreditScore(Integer publisherCreditScore) {
        this.publisherCreditScore = publisherCreditScore;
    }

    public Integer getViolationCount() {
        return violationCount;
    }

    public void setViolationCount(Integer violationCount) {
        this.violationCount = violationCount;
    }
}
