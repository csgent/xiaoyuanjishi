package com.csu.loop.job;

import com.csu.loop.service.DashboardService;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.context.ApplicationListener;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * M11 看板日聚合任务。
 *
 * <p>每日 01:00 聚合昨日（T-1）的发布量、成交量、捐赠量、违约量、活跃用户数，
 * 以 stat_date 为主键覆盖写入 t_stat_daily。ON DUPLICATE KEY UPDATE 保证幂等：
 * 同一统计日连续执行多次只会保留一行，不产生重复数据。</p>
 */
@Component
public class AggregateJob implements ApplicationListener<ContextRefreshedEvent> {

    /** 每日 01:00:00 触发（秒 分 时 日 月 周） */
    public static final String CRON = "0 0 1 * * ?";

    private static final Log LOG = LogFactory.getLog(AggregateJob.class);

    private final DashboardService dashboardService;
    private final AtomicBoolean bootstrapped = new AtomicBoolean(false);

    public AggregateJob(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    /**
     * 每日 01:00 聚合昨日；异常只记日志，不中断后续调度。
     * 事务在 DashboardServiceImpl#aggregate（public）上，单条汇总 SQL 原子覆盖写。
     */
    @Scheduled(cron = CRON)
    public void aggregateYesterday() {
        LocalDate yesterday = LocalDate.now().minusDays(1);
        try {
            dashboardService.aggregate(yesterday);
            LOG.info("AggregateJob 每日聚合完成, statDate=" + yesterday);
        } catch (RuntimeException ex) {
            LOG.warn("AggregateJob 每日聚合失败, statDate=" + yesterday, ex);
        }
    }

    /**
     * 应用启动时补跑一次昨日聚合，保证部署后 T-1 看板数据立即可读；
     * 覆盖写幂等，重启、补跑不会造成重复行或重复计数。
     */
    @Override
    public void onApplicationEvent(ContextRefreshedEvent event) {
        if (!bootstrapped.compareAndSet(false, true)) {
            return;
        }
        LocalDate yesterday = LocalDate.now().minusDays(1);
        try {
            dashboardService.aggregate(yesterday);
            LOG.info("AggregateJob 启动补跑完成, statDate=" + yesterday);
        } catch (RuntimeException ex) {
            LOG.warn("AggregateJob 启动补跑失败（不影响启动，等待 01:00 任务或手动触发）, statDate=" + yesterday, ex);
        }
    }
}
