package com.csu.loop.vo;

import java.util.ArrayList;
import java.util.List;

/**
 * API-32 物品筛选项字典。
 */
public class ItemFilterOptionsVO {

    private List<ItemFilterCategoryVO> categories = new ArrayList<>();
    private List<ItemFilterOptionVO> conditions = new ArrayList<>();
    private List<String> campuses = new ArrayList<>();
    private List<ItemFilterPriceRangeVO> priceRanges = new ArrayList<>();
    private int keywordMaxLength;
    private int maxPageSize;

    public List<ItemFilterCategoryVO> getCategories() {
        return categories;
    }

    public void setCategories(List<ItemFilterCategoryVO> categories) {
        this.categories = categories == null ? new ArrayList<>() : categories;
    }

    public List<ItemFilterOptionVO> getConditions() {
        return conditions;
    }

    public void setConditions(List<ItemFilterOptionVO> conditions) {
        this.conditions = conditions == null ? new ArrayList<>() : conditions;
    }

    public List<String> getCampuses() {
        return campuses;
    }

    public void setCampuses(List<String> campuses) {
        this.campuses = campuses == null ? new ArrayList<>() : campuses;
    }

    public List<ItemFilterPriceRangeVO> getPriceRanges() {
        return priceRanges;
    }

    public void setPriceRanges(List<ItemFilterPriceRangeVO> priceRanges) {
        this.priceRanges = priceRanges == null ? new ArrayList<>() : priceRanges;
    }

    public int getKeywordMaxLength() {
        return keywordMaxLength;
    }

    public void setKeywordMaxLength(int keywordMaxLength) {
        this.keywordMaxLength = keywordMaxLength;
    }

    public int getMaxPageSize() {
        return maxPageSize;
    }

    public void setMaxPageSize(int maxPageSize) {
        this.maxPageSize = maxPageSize;
    }
}
