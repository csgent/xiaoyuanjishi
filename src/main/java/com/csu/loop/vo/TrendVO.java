package com.csu.loop.vo;

import java.util.List;
import java.util.Map;

/**
 * API-40 发布量与成交量趋势（双序列，缺失日期补 0）。
 *
 * <p>points 按日期升序给出每天的双指标；dates / publishSeries / dealSeries
 * 是同一序列的三种便捷表示，可直接喂给折线图。三个数组长度恒为 days。</p>
 */
public class TrendVO {

    /** 查询天数（1~90，缺省 30） */
    private int days;
    /** 区间起始日期（yyyy-MM-dd） */
    private String startDate;
    /** 区间结束日期（yyyy-MM-dd，T-1） */
    private String endDate;
    /** 日期序列，升序 */
    private List<String> dates;
    /** 发布量序列，与 dates 一一对应，缺失日期为 0 */
    private List<Long> publishSeries;
    /** 成交量序列，与 dates 一一对应，缺失日期为 0 */
    private List<Long> dealSeries;
    /** 每日数据点（date + publishCount + dealCount），升序 */
    private List<TrendPointVO> points;
    /** 最近一次聚合写入时间（yyyy-MM-dd HH:mm:ss），尚未聚合时为 null */
    private String updatedAt;
    /** 指标口径说明，key 为指标字段名 */
    private Map<String, String> meta;

    public int getDays() {
        return days;
    }

    public void setDays(int days) {
        this.days = days;
    }

    public String getStartDate() {
        return startDate;
    }

    public void setStartDate(String startDate) {
        this.startDate = startDate;
    }

    public String getEndDate() {
        return endDate;
    }

    public void setEndDate(String endDate) {
        this.endDate = endDate;
    }

    public List<String> getDates() {
        return dates;
    }

    public void setDates(List<String> dates) {
        this.dates = dates;
    }

    public List<Long> getPublishSeries() {
        return publishSeries;
    }

    public void setPublishSeries(List<Long> publishSeries) {
        this.publishSeries = publishSeries;
    }

    public List<Long> getDealSeries() {
        return dealSeries;
    }

    public void setDealSeries(List<Long> dealSeries) {
        this.dealSeries = dealSeries;
    }

    public List<TrendPointVO> getPoints() {
        return points;
    }

    public void setPoints(List<TrendPointVO> points) {
        this.points = points;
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
