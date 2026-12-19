package com.csu.loop.vo;

import java.math.BigDecimal;
import java.util.Map;

/**
 * API-39 看板指标概览。
 *
 * <p>六项指标：publishCount（发布量）、dealCount（成交量）、dealRate（成交率）、
 * donationCount（捐赠量）、breachRate（违约率）、activeUserCount（活跃用户数）。
 * meta 为逐项统计口径说明，便于页面展示；updatedAt 为最近一次聚合写入时间。</p>
 */
public class OverviewVO {

    /** 汇总行对应的统计日期（yyyy-MM-dd，正常为 T-1） */
    private String statDate;
    /** 发布量 */
    private long publishCount;
    /** 成交量 */
    private long dealCount;
    /** 成交率 = 成交量 / 发布量 * 100，保留两位小数，单位 % */
    private BigDecimal dealRate;
    /** 捐赠量 */
    private long donationCount;
    /** 违约率 = 违约量 / (成交量 + 违约量) * 100，保留两位小数，单位 % */
    private BigDecimal breachRate;
    /** 活跃用户数 */
    private long activeUserCount;
    /** 最近一次聚合写入时间（yyyy-MM-dd HH:mm:ss），尚未聚合时为 null */
    private String updatedAt;
    /** 指标口径说明，key 为指标字段名 */
    private Map<String, String> meta;

    public String getStatDate() {
        return statDate;
    }

    public void setStatDate(String statDate) {
        this.statDate = statDate;
    }

    public long getPublishCount() {
        return publishCount;
    }

    public void setPublishCount(long publishCount) {
        this.publishCount = publishCount;
    }

    public long getDealCount() {
        return dealCount;
    }

    public void setDealCount(long dealCount) {
        this.dealCount = dealCount;
    }

    public BigDecimal getDealRate() {
        return dealRate;
    }

    public void setDealRate(BigDecimal dealRate) {
        this.dealRate = dealRate;
    }

    public long getDonationCount() {
        return donationCount;
    }

    public void setDonationCount(long donationCount) {
        this.donationCount = donationCount;
    }

    public BigDecimal getBreachRate() {
        return breachRate;
    }

    public void setBreachRate(BigDecimal breachRate) {
        this.breachRate = breachRate;
    }

    public long getActiveUserCount() {
        return activeUserCount;
    }

    public void setActiveUserCount(long activeUserCount) {
        this.activeUserCount = activeUserCount;
    }

    public String getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(String updatedAt) {
        this.updatedAt = updatedAt;
    }

    public Map<String, String> getMeta() {
        return meta;
    }

    public void setMeta(Map<String, String> meta) {
        this.meta = meta;
    }
}
