package com.csu.loop.vo;

/**
 * API-40 趋势序列中的单日数据点。无汇总数据的日期发布量与成交量均为 0。
 */
public class TrendPointVO {

    /** 日期（yyyy-MM-dd） */
    private String date;
    /** 当日发布量，缺失日期为 0 */
    private long publishCount;
    /** 当日成交量，缺失日期为 0 */
    private long dealCount;

    public TrendPointVO() {
    }

    public TrendPointVO(String date, long publishCount, long dealCount) {
        this.date = date;
        this.publishCount = publishCount;
        this.dealCount = dealCount;
    }

    public String getDate() {
        return date;
    }

    public void setDate(String date) {
        this.date = date;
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
}
