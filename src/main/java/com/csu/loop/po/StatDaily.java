package com.csu.loop.po;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 看板日汇总表 t_stat_daily（M11 预聚合）。
 *
 * <p>每日 01:00 由 AggregateJob 聚合 T-1 写入，以 statDate 为主键覆盖写；
 * 看板只读本表，不实时扫描业务明细表。</p>
 */
public class StatDaily {

    /** 统计日期（自然日） */
    private LocalDate statDate;
    /** 发布量：当日新建物品数 */
    private long publishCount;
    /** 成交量：当日完成流转单数 */
    private long dealCount;
    /** 捐赠量：当日审核通过数 */
    private long donationCount;
    /** 违约量：当日违约流转单数 */
    private long breachCount;
    /** 活跃用户数：当日有业务行为的去重用户数 */
    private long activeUserCount;
    /** 首次聚合写入时间 */
    private LocalDateTime createdAt;
    /** 最近一次聚合覆盖时间 */
    private LocalDateTime updatedAt;

    public LocalDate getStatDate() {
        return statDate;
    }

    public void setStatDate(LocalDate statDate) {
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

    public long getDonationCount() {
        return donationCount;
    }

    public void setDonationCount(long donationCount) {
        this.donationCount = donationCount;
    }

    public long getBreachCount() {
        return breachCount;
    }

    public void setBreachCount(long breachCount) {
        this.breachCount = breachCount;
    }

    public long getActiveUserCount() {
        return activeUserCount;
    }

    public void setActiveUserCount(long activeUserCount) {
        this.activeUserCount = activeUserCount;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
