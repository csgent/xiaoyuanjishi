package com.csu.loop.service.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.csu.loop.common.BusinessException;
import com.csu.loop.mapper.StatDailyMapper;
import com.csu.loop.po.StatDaily;
import com.csu.loop.vo.OverviewVO;
import com.csu.loop.vo.TrendPointVO;
import com.csu.loop.vo.TrendVO;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

/**
 * M11 看板服务：概览口径换算、趋势补零、days 上限校验与聚合幂等合同。
 */
public class DashboardServiceImplTest {

    private static final LocalDate TODAY = LocalDate.now();
    private static final LocalDate YESTERDAY = TODAY.minusDays(1);

    @Test
    public void overviewComputesSixMetricsFromAggregateRow() {
        InMemoryStatDailyMapper mapper = new InMemoryStatDailyMapper();
        mapper.put(row(YESTERDAY, 4, 3, 2, 1, 5));
        DashboardServiceImpl service = new DashboardServiceImpl(mapper);

        OverviewVO vo = service.overview();

        assertEquals(YESTERDAY.toString(), vo.getStatDate());
        assertEquals(4L, vo.getPublishCount());
        assertEquals(3L, vo.getDealCount());
        assertEquals(new BigDecimal("75.00"), vo.getDealRate());
        assertEquals(2L, vo.getDonationCount());
        assertEquals(new BigDecimal("25.00"), vo.getBreachRate());
        assertEquals(5L, vo.getActiveUserCount());
        assertEquals("2026-12-19 01:00:05", vo.getUpdatedAt());
        assertEquals(6, vo.getMeta().size());
        for (String key : new String[]{"publishCount", "dealCount", "dealRate",
                "donationCount", "breachRate", "activeUserCount"}) {
            assertNotNull("missing meta " + key, vo.getMeta().get(key));
            assertFalse(vo.getMeta().get(key).trim().isEmpty());
        }
        // 只读汇总表：整个 overview 过程不触碰任何业务明细 Mapper
        assertEquals(1, mapper.readCalls);
        assertEquals(0, mapper.upsertCalls);
    }

    @Test
    public void overviewWithoutAnyAggregateRowReturnsZerosAndZeroRates() {
        InMemoryStatDailyMapper mapper = new InMemoryStatDailyMapper();
        DashboardServiceImpl service = new DashboardServiceImpl(mapper);

        OverviewVO vo = service.overview();

        assertEquals(YESTERDAY.toString(), vo.getStatDate());
        assertEquals(0L, vo.getPublishCount());
        assertEquals(0L, vo.getDealCount());
        assertEquals(new BigDecimal("0.00"), vo.getDealRate());
        assertEquals(0L, vo.getDonationCount());
        assertEquals(new BigDecimal("0.00"), vo.getBreachRate());
        assertEquals(0L, vo.getActiveUserCount());
        assertNull(vo.getUpdatedAt());
        assertEquals(6, vo.getMeta().size());
    }

    @Test
    public void overviewUsesLatestAggregatedDayBeforeToday() {
        InMemoryStatDailyMapper mapper = new InMemoryStatDailyMapper();
        mapper.put(row(TODAY.minusDays(3), 1, 1, 0, 0, 1));
        mapper.put(row(YESTERDAY, 2, 0, 0, 0, 1));
        mapper.put(row(TODAY, 99, 99, 99, 99, 99));
        DashboardServiceImpl service = new DashboardServiceImpl(mapper);

        OverviewVO vo = service.overview();

        assertEquals(YESTERDAY.toString(), vo.getStatDate());
        assertEquals(2L, vo.getPublishCount());
        assertEquals(new BigDecimal("0.00"), vo.getDealRate());
    }

    @Test
    public void trendFillsMissingDatesWithZeroAndKeepsAscendingContinuousDates() {
        InMemoryStatDailyMapper mapper = new InMemoryStatDailyMapper();
        mapper.put(row(YESTERDAY, 8, 3, 0, 0, 4));
        mapper.put(row(TODAY.minusDays(3), 5, 2, 0, 0, 2));
        mapper.put(row(TODAY.minusDays(120), 100, 100, 0, 0, 100));
        DashboardServiceImpl service = new DashboardServiceImpl(mapper);

        for (int days : new int[]{7, 30, 90}) {
            TrendVO vo = service.trend(days);

            assertEquals(days, vo.getDays());
            assertEquals(days, vo.getPoints().size());
            assertEquals(days, vo.getDates().size());
            assertEquals(days, vo.getPublishSeries().size());
            assertEquals(days, vo.getDealSeries().size());
            assertEquals(YESTERDAY.toString(), vo.getEndDate());
            assertEquals(TODAY.minusDays(days).toString(), vo.getStartDate());
            assertEquals(TODAY.minusDays(days).toString(), vo.getDates().get(0));

            // 空缺日期补 0 而非跳过
            assertEquals(0L, (long) vo.getPublishSeries().get(0));
            assertEquals(0L, (long) vo.getDealSeries().get(0));
            assertEquals(0L, vo.getPoints().get(1).getPublishCount());
            assertEquals(0L, vo.getPoints().get(1).getDealCount());

            // 有数据的日期按位置对齐，双序列与 points 一致
            assertEquals(8L, (long) vo.getPublishSeries().get(days - 1));
            assertEquals(3L, (long) vo.getDealSeries().get(days - 1));
            assertEquals(5L, (long) vo.getPublishSeries().get(days - 3));
            assertEquals(2L, (long) vo.getDealSeries().get(days - 3));
            long publishSum = 0L;
            long dealSum = 0L;
            for (int i = 0; i < days; i++) {
                TrendPointVO point = vo.getPoints().get(i);
                assertEquals(vo.getDates().get(i), point.getDate());
                assertEquals((long) vo.getPublishSeries().get(i), point.getPublishCount());
                assertEquals((long) vo.getDealSeries().get(i), point.getDealCount());
                publishSum += point.getPublishCount();
                dealSum += point.getDealCount();
                if (i > 0) {
                    assertEquals(LocalDate.parse(vo.getDates().get(i - 1)).plusDays(1),
                            LocalDate.parse(point.getDate()));
                }
            }
            assertEquals(13L, publishSum);
            assertEquals(5L, dealSum);
            assertEquals("2026-12-19 01:00:05", vo.getUpdatedAt());
            assertNotNull(vo.getMeta().get("publishCount"));
            assertNotNull(vo.getMeta().get("dealCount"));
            assertNotNull(vo.getMeta().get("zeroFill"));
        }
    }

    @Test
    public void trendDefaultsTo30DaysWhenDaysIsNull() {
        DashboardServiceImpl service = new DashboardServiceImpl(new InMemoryStatDailyMapper());

        TrendVO vo = service.trend(null);

        assertEquals(30, vo.getDays());
        assertEquals(30, vo.getPoints().size());
    }

    @Test
    public void trendRejectsDaysOutsideOneToNinetyWith20001() {
        DashboardServiceImpl service = new DashboardServiceImpl(new InMemoryStatDailyMapper());

        for (int days : new int[]{-1, 0, 91, 365}) {
            try {
                service.trend(days);
                fail("days=" + days + " should be rejected");
            } catch (BusinessException expected) {
                assertEquals(20001, expected.getCode());
            }
        }
    }

    @Test
    public void aggregateUsesHalfOpenDayRange() {
        InMemoryStatDailyMapper mapper = new InMemoryStatDailyMapper();
        DashboardServiceImpl service = new DashboardServiceImpl(mapper);
        LocalDate day = TODAY.minusDays(10);

        service.aggregate(day);

        assertEquals(day, mapper.lastStatDate);
        assertEquals(day.atStartOfDay(), mapper.lastStart);
        assertEquals(day.plusDays(1).atStartOfDay(), mapper.lastEnd);
        assertEquals(1, mapper.upsertCalls);
    }

    @Test
    public void aggregateDefaultsToYesterday() {
        InMemoryStatDailyMapper mapper = new InMemoryStatDailyMapper();
        DashboardServiceImpl service = new DashboardServiceImpl(mapper);

        service.aggregate(null);

        assertEquals(YESTERDAY, mapper.lastStatDate);
        assertEquals(YESTERDAY.atStartOfDay(), mapper.lastStart);
        assertEquals(TODAY.atStartOfDay(), mapper.lastEnd);
    }

    @Test
    public void aggregateTwiceKeepsOneRowPerStatDate() {
        InMemoryStatDailyMapper mapper = new InMemoryStatDailyMapper();
        DashboardServiceImpl service = new DashboardServiceImpl(mapper);
        LocalDate day = TODAY.minusDays(2);

        service.aggregate(day);
        service.aggregate(day);

        assertEquals(2, mapper.upsertCalls);
        assertEquals(1, mapper.rows.size());
        assertTrue(mapper.rows.containsKey(day));
    }

    @Test
    public void aggregateRejectsTodayAndFutureDatesWith20001() {
        InMemoryStatDailyMapper mapper = new InMemoryStatDailyMapper();
        DashboardServiceImpl service = new DashboardServiceImpl(mapper);

        for (LocalDate day : new LocalDate[]{TODAY, TODAY.plusDays(1)}) {
            try {
                service.aggregate(day);
                fail("day=" + day + " should be rejected");
            } catch (BusinessException expected) {
                assertEquals(20001, expected.getCode());
            }
        }
        assertEquals(0, mapper.upsertCalls);
    }

    private static StatDaily row(LocalDate statDate, long publishCount, long dealCount,
                                 long donationCount, long breachCount, long activeUserCount) {
        StatDaily row = new StatDaily();
        row.setStatDate(statDate);
        row.setPublishCount(publishCount);
        row.setDealCount(dealCount);
        row.setDonationCount(donationCount);
        row.setBreachCount(breachCount);
        row.setActiveUserCount(activeUserCount);
        row.setCreatedAt(LocalDateTime.of(2026, 12, 19, 1, 0, 5));
        row.setUpdatedAt(LocalDateTime.of(2026, 12, 19, 1, 0, 5));
        return row;
    }

    /**
     * 内存版汇总表 Mapper：select 仅读内存行；upsertDaily 以 stat_date 为 key 覆盖写（模拟主键幂等）。
     */
    private static class InMemoryStatDailyMapper implements StatDailyMapper {

        private final Map<LocalDate, StatDaily> rows = new LinkedHashMap<>();
        private int readCalls;
        private int upsertCalls;
        private LocalDate lastStatDate;
        private LocalDateTime lastStart;
        private LocalDateTime lastEnd;

        void put(StatDaily row) {
            rows.put(row.getStatDate(), row);
        }

        @Override
        public StatDaily selectByDate(LocalDate statDate) {
            readCalls++;
            return rows.get(statDate);
        }

        @Override
        public StatDaily selectLatestBefore(LocalDate date) {
            readCalls++;
            StatDaily latest = null;
            for (StatDaily row : rows.values()) {
                if (row.getStatDate().isBefore(date)
                        && (latest == null || row.getStatDate().isAfter(latest.getStatDate()))) {
                    latest = row;
                }
            }
            return latest;
        }

        @Override
        public List<StatDaily> selectBetween(LocalDate startDate, LocalDate endDate) {
            readCalls++;
            List<StatDaily> result = new ArrayList<>();
            for (StatDaily row : rows.values()) {
                if (!row.getStatDate().isBefore(startDate) && !row.getStatDate().isAfter(endDate)) {
                    result.add(row);
                }
            }
            result.sort((a, b) -> a.getStatDate().compareTo(b.getStatDate()));
            return result;
        }

        @Override
        public int upsertDaily(LocalDate statDate, LocalDateTime start, LocalDateTime end) {
            upsertCalls++;
            lastStatDate = statDate;
            lastStart = start;
            lastEnd = end;
            StatDaily row = rows.get(statDate);
            if (row == null) {
                row = new StatDaily();
                row.setStatDate(statDate);
                row.setUpdatedAt(LocalDateTime.now());
                rows.put(statDate, row);
                return 1;
            }
            row.setUpdatedAt(LocalDateTime.now());
            return 2;
        }
    }
}
