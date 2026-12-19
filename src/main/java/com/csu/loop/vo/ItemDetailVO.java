package com.csu.loop.vo;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 物品详情。
 */
public class ItemDetailVO {

    private Integer id;
    private Integer ownerId;
    private String title;
    private Integer categoryId;
    private String categoryName;
    private String conditionLevel;
    private String tradeMode;
    private String expectItem;
    private BigDecimal price;
    private String campus;
    private String tradePlace;
    private String description;
    private Integer status;
    private Integer viewCount;
    private String createdAt;
    private String coverUrl;
    private List<String> images = new ArrayList<>();
    private String sellerNickname;
    private Integer sellerCreditScore;
    private String sellerCreditLevel;
    private List<ItemRecommendationVO> recommendations = new ArrayList<>();

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Integer getOwnerId() {
        return ownerId;
    }

    public void setOwnerId(Integer ownerId) {
        this.ownerId = ownerId;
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

    public String getTradePlace() {
        return tradePlace;
    }

    public void setTradePlace(String tradePlace) {
        this.tradePlace = tradePlace;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public Integer getViewCount() {
        return viewCount;
    }

    public void setViewCount(Integer viewCount) {
        this.viewCount = viewCount;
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

    public String getSellerNickname() {
        return sellerNickname;
    }

    public void setSellerNickname(String sellerNickname) {
        this.sellerNickname = sellerNickname;
    }

    public Integer getSellerCreditScore() {
        return sellerCreditScore;
    }

    public void setSellerCreditScore(Integer sellerCreditScore) {
        this.sellerCreditScore = sellerCreditScore;
    }

    public String getSellerCreditLevel() {
        return sellerCreditLevel;
    }

    public void setSellerCreditLevel(String sellerCreditLevel) {
        this.sellerCreditLevel = sellerCreditLevel;
    }

    public List<ItemRecommendationVO> getRecommendations() {
        return recommendations;
    }

    public void setRecommendations(List<ItemRecommendationVO> recommendations) {
        this.recommendations = recommendations == null ? new ArrayList<>() : recommendations;
    }
}
