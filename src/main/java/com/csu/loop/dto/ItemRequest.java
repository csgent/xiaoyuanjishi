package com.csu.loop.dto;

import com.fasterxml.jackson.annotation.JsonAlias;

import java.math.BigDecimal;
import java.util.List;

/**
 * 发布、编辑物品的请求体。
 *
 * <p>编辑时所有字段都可为空，为空表示不修改；图片列表为 null 表示保留原图，
 * 传空数组表示清空图片。</p>
 */
public class ItemRequest {

    private String title;
    @JsonAlias("category_id")
    private Integer categoryId;
    @JsonAlias({"condition", "condition_level"})
    private String conditionLevel;
    @JsonAlias({"mode", "trade_mode"})
    private String tradeMode;
    @JsonAlias({"expect_item", "expect"})
    private String expectItem;
    private BigDecimal price;
    private String campus;
    @JsonAlias("trade_place")
    private String tradePlace;
    @JsonAlias("desc")
    private String description;
    @JsonAlias({"imageUrls", "imageList"})
    private List<String> images;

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

    public List<String> getImages() {
        return images;
    }

    public void setImages(List<String> images) {
        this.images = images;
    }
}