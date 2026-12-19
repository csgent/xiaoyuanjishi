package com.csu.loop.service;

import com.csu.loop.vo.OverviewVO;
import com.csu.loop.vo.TrendVO;

import java.time.LocalDate;

/**
 * M11 数据看板服务（API-39、API-40）。
 *
 * <p>看板查询只读预聚合表 t_stat_daily，不实时扫描业务明细表；
 * 聚合任务按自然日汇总明细后覆盖写入汇总表。</p>
 */
public interface DashboardService {

    /**
     * API-39：读取 T-1（最近一个已聚合自然日）的六项指标概览。
     */
    OverviewVO overview();

    /**
     * API-40：最近 days 个自然日的发布量与成交量双序列，缺失日期补 0。
     *
     * @param days 天数，缺省 30，允许 1~90；超过 90 抛出 20001
     */
    TrendVO trend(Integer days);

    /**
     * 聚合指定自然日并覆盖写入 t_stat_daily；重复执行幂等。
     *
     * @param day 统计日，null 表示昨日（T-1）；仅允许今日之前
     */
    void aggregate(LocalDate day);
}
