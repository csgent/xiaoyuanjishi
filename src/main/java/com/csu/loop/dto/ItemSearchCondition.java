package com.csu.loop.dto;

import java.math.BigDecimal;

/**
 * Service 归一化后的检索条件，只供 Mapper 使用。
 *
 * <p>sortKey 只能是 Service 计算出的内部常量；keywordPattern 已完成 LIKE 转义。</p>
 */
public class ItemSearchCondition {

    private String keywordPattern;
    private Integer categoryId;
    private String conditionLevel;
    private BigDecimal minPrice;
    private BigDecimal maxPrice;
    private String campus;
    private String sortKey;
    private long offset;
    private int pageSize;

    public String getKeywordPattern() {
        return keywordPattern;
    }

    public void setKeywordPattern(String keywordPattern) {
        this.keywordPattern = keywordPattern;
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

    public BigDecimal getMinPrice() {
        return minPrice;
    }

    public void setMinPrice(BigDecimal minPrice) {
        this.minPrice = minPrice;
    }

    public BigDecimal getMaxPrice() {
        return maxPrice;
    }

    public void setMaxPrice(BigDecimal maxPrice) {
        this.maxPrice = maxPrice;
    }

    public String getCampus() {
        return campus;
    }

    public void setCampus(String campus) {
        this.campus = campus;
    }

    public String getSortKey() {
        return sortKey;
    }

    public void setSortKey(String sortKey) {
        this.sortKey = sortKey;
    }

    public long getOffset() {
        return offset;
    }

    public void setOffset(long offset) {
        this.offset = offset;
    }

    public int getPageSize() {
        return pageSize;
    }

    public void setPageSize(int pageSize) {
        this.pageSize = pageSize;
    }
}
