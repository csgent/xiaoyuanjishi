package com.csu.loop.mapper;

import com.csu.loop.po.StatDaily;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 看板日汇总表 t_stat_daily 数据访问。
 *
 * <p>仅对汇总表做读写；唯一的聚合 SQL（upsertDaily）从业务明细表汇总出统计日各项指标，
 * 以 stat_date 主键覆盖写实现幂等。看板查询方法只读 t_stat_daily。</p>
 */
public interface StatDailyMapper {

    /**
     * 按日期查询汇总行。
     */
    StatDaily selectByDate(@Param("statDate") LocalDate statDate);

    /**
     * 查询 date 之前（不含 date）最近一日的汇总行，用于取 T-1 概览。
     */
    StatDaily selectLatestBefore(@Param("date") LocalDate date);

    /**
     * 查询 [startDate, endDate] 闭区间内的汇总行，按日期升序。
     */
    List<StatDaily> selectBetween(@Param("startDate") LocalDate startDate,
                                  @Param("endDate") LocalDate endDate);

    /**
     * 聚合 [start, end) 内的业务明细并覆盖写入 statDate 的汇总行。
     *
     * @param statDate 统计日期（主键）
     * @param start    自然日起点（含）
     * @param end      自然日终点（不含）
     * @return 受影响行数（仅用于确认语句已执行，业务不依赖具体取值）
     */
    int upsertDaily(@Param("statDate") LocalDate statDate,
                    @Param("start") LocalDateTime start,
                    @Param("end") LocalDateTime end);
}
