package com.csu.loop.service.impl;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.ResultCode;
import com.csu.loop.mapper.StatDailyMapper;
import com.csu.loop.po.StatDaily;
import com.csu.loop.service.DashboardService;
import com.csu.loop.vo.OverviewVO;
import com.csu.loop.vo.TrendPointVO;
import com.csu.loop.vo.TrendVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * M11 数据看板实现。
 *
 * <p>查询路径只读 t_stat_daily：overview 取今日之前最新一行（正常为 T-1），
 * trend 取最近 days 天的汇总行并在内存中补齐缺失日期为 0。
 * 聚合路径由 AggregateJob 驱动，以 stat_date 主键覆盖写，重复执行不新增行。</p>
 */
@Service
public class DashboardServiceImpl implements DashboardService {

    /** 趋势默认天数 */
    public static final int DEFAULT_TREND_DAYS = 30;
    /** 趋势最大天数，超过返回 20001 */
    public static final int MAX_TREND_DAYS = 90;

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal ZERO_RATE = new BigDecimal("0.00");

    /* ==================== 指标口径（随接口 meta 返回） ==================== */

    private static final String META_PUBLISH =
            "发布量：统计日 00:00:00（含）至次日 00:00:00（不含）内新建的物品数，按 t_item.created_at 归属统计日；之后被下架或逻辑删除的历史发布仍计入。";
    private static final String META_DEAL =
            "成交量：统计日 00:00:00（含）至次日 00:00:00（不含）内完成的流转单数，按 t_order.finish_time 归属统计日且 order_status=3（已完成）。";
    private static final String META_DEAL_RATE =
            "成交率 = 成交量 ÷ 发布量 × 100%，保留两位小数（四舍五入），单位 %；发布量为 0 时记为 0.00%。";
    private static final String META_DONATION =
            "捐赠量：统计日 00:00:00（含）至次日 00:00:00（不含）内审核通过的捐赠申请数，按不可变审核事件表 t_donation_audit.audit_time 归属统计日且 audit_result=1（通过）；审核事件与申请状态变更在同一事务写入，不随后续记录更新而漂移。";
    private static final String META_BREACH_RATE =
            "违约率 = 当日违约单数 ÷（当日完成单数 + 当日违约单数）× 100%，保留两位小数（四舍五入），单位 %；分母为 0 时记为 0.00%。当日违约单数按 t_order.finish_time 归属统计日且 order_status=5（违约）。";
    private static final String META_ACTIVE_USER =
            "活跃用户数：统计日 00:00:00（含）至次日 00:00:00（不含）内，在 t_item 发布物品（owner_id）、在 t_order 发起或接收流转（initiator_id、receiver_id）、在 t_donation 提交捐赠申请（donor_id）、在 t_review 提交评价（from_user_id）、在 t_credit_log 产生积分流水（user_id）的去重用户数，排除 user_id 为 0 或负数的系统记录。";
    private static final String META_ZERO_FILL =
            "缺失日期的发布量与成交量均补 0，日期连续升序返回，不跳过日期、不产生断点。";
    private static final String META_TREND_RANGE =
            "统计区间为截至昨日（T-1）的最近 days 个自然日（含首尾）；days 缺省 30，允许 1~90，超过 90 返回 20001，前端提供 7/30/90 三档。";

    private final StatDailyMapper statDailyMapper;

    public DashboardServiceImpl(StatDailyMapper statDailyMapper) {
        this.statDailyMapper = statDailyMapper;
    }

    @Override
    public OverviewVO overview() {
        LocalDate today = LocalDate.now();
        LocalDate yesterday = today.minusDays(1);
        StatDaily row = statDailyMapper.selectLatestBefore(today);
        return buildOverview(row, yesterday);
    }

    @Override
    public TrendVO trend(Integer days) {
        int range = days == null ? DEFAULT_TREND_DAYS : days;
        if (range < 1 || range > MAX_TREND_DAYS) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "days 必须在 1~90 之间");
        }
        LocalDate today = LocalDate.now();
        LocalDate yesterday = today.minusDays(1);
        LocalDate startDate = yesterday.minusDays(range - 1L);

        List<StatDaily> rows = statDailyMapper.selectBetween(startDate, yesterday);
        Map<LocalDate, StatDaily> rowByDate = new HashMap<>();
        for (StatDaily row : rows) {
            rowByDate.put(row.getStatDate(), row);
        }

        List<String> dates = new ArrayList<>(range);
        List<Long> publishSeries = new ArrayList<>(range);
        List<Long> dealSeries = new ArrayList<>(range);
        List<TrendPointVO> points = new ArrayList<>(range);
        for (int i = 0; i < range; i++) {
            LocalDate date = startDate.plusDays(i);
            StatDaily row = rowByDate.get(date);
            long publishCount = row == null ? 0L : row.getPublishCount();
            long dealCount = row == null ? 0L : row.getDealCount();
            String dateText = DATE_FORMATTER.format(date);
            dates.add(dateText);
            publishSeries.add(publishCount);
            dealSeries.add(dealCount);
            points.add(new TrendPointVO(dateText, publishCount, dealCount));
        }

        StatDaily latest = statDailyMapper.selectLatestBefore(today);
        TrendVO vo = new TrendVO();
        vo.setDays(range);
        vo.setStartDate(DATE_FORMATTER.format(startDate));
        vo.setEndDate(DATE_FORMATTER.format(yesterday));
        vo.setDates(dates);
        vo.setPublishSeries(publishSeries);
        vo.setDealSeries(dealSeries);
        vo.setPoints(points);
        vo.setUpdatedAt(latest == null ? null : formatDateTime(latest.getUpdatedAt()));
        vo.setMeta(buildTrendMeta());
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void aggregate(LocalDate day) {
        LocalDate today = LocalDate.now();
        LocalDate target = day == null ? today.minusDays(1) : day;
        if (!target.isBefore(today)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "只能聚合今日之前的自然日");
        }
        statDailyMapper.upsertDaily(target, target.atStartOfDay(), target.plusDays(1).atStartOfDay());
    }

    private OverviewVO buildOverview(StatDaily row, LocalDate defaultStatDate) {
        long publishCount = 0L;
        long dealCount = 0L;
        long donationCount = 0L;
        long breachCount = 0L;
        long activeUserCount = 0L;
        LocalDate statDate = defaultStatDate;
        String updatedAt = null;
        if (row != null) {
            publishCount = row.getPublishCount();
            dealCount = row.getDealCount();
            donationCount = row.getDonationCount();
            breachCount = row.getBreachCount();
            activeUserCount = row.getActiveUserCount();
            statDate = row.getStatDate() == null ? defaultStatDate : row.getStatDate();
            updatedAt = formatDateTime(row.getUpdatedAt());
        }

        OverviewVO vo = new OverviewVO();
        vo.setStatDate(DATE_FORMATTER.format(statDate));
        vo.setPublishCount(publishCount);
        vo.setDealCount(dealCount);
        vo.setDealRate(percent(dealCount, publishCount));
        vo.setDonationCount(donationCount);
        vo.setBreachRate(percent(breachCount, dealCount + breachCount));
        vo.setActiveUserCount(activeUserCount);
        vo.setUpdatedAt(updatedAt);
        vo.setMeta(buildOverviewMeta());
        return vo;
    }

    /**
     * 计算百分比形式的比率（保留两位小数，四舍五入）；分母为 0 时返回 0.00。
     */
    private BigDecimal percent(long numerator, long denominator) {
        if (denominator <= 0L) {
            return ZERO_RATE;
        }
        return BigDecimal.valueOf(numerator)
                .multiply(HUNDRED)
                .divide(BigDecimal.valueOf(denominator), 2, RoundingMode.HALF_UP);
    }

    private String formatDateTime(LocalDateTime value) {
        return value == null ? null : DATE_TIME_FORMATTER.format(value);
    }

    private Map<String, String> buildOverviewMeta() {
        Map<String, String> meta = new LinkedHashMap<>();
        meta.put("publishCount", META_PUBLISH);
        meta.put("dealCount", META_DEAL);
        meta.put("dealRate", META_DEAL_RATE);
        meta.put("donationCount", META_DONATION);
        meta.put("breachRate", META_BREACH_RATE);
        meta.put("activeUserCount", META_ACTIVE_USER);
        return meta;
    }

    private Map<String, String> buildTrendMeta() {
        Map<String, String> meta = new LinkedHashMap<>();
        meta.put("publishCount", META_PUBLISH);
        meta.put("dealCount", META_DEAL);
        meta.put("zeroFill", META_ZERO_FILL);
        meta.put("range", META_TREND_RANGE);
        return meta;
    }
}
