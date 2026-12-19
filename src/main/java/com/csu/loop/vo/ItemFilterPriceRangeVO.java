package com.csu.loop.vo;

import java.math.BigDecimal;

/**
 * 价格区间快捷项，对应 API-31 的 minPrice/maxPrice（两端包含）。
 */
public class ItemFilterPriceRangeVO {

    private BigDecimal minPrice;
    private BigDecimal maxPrice;
    private String label;

    public ItemFilterPriceRangeVO() {
    }

    public ItemFilterPriceRangeVO(BigDecimal minPrice, BigDecimal maxPrice, String label) {
        this.minPrice = minPrice;
        this.maxPrice = maxPrice;
        this.label = label;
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

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }
}
