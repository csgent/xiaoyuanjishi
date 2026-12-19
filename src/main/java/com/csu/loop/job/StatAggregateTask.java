package com.csu.loop.job;

import com.csu.loop.service.DashboardService;

/**
 * DDD 文档中使用的任务名，保留为 {@link AggregateJob} 的兼容别名。
 *
 * <p>本类不注册为 Spring Bean，避免与 {@link AggregateJob} 重复调度；
 * 实际定时与启动补跑由 AggregateJob 承担。</p>
 */
@Deprecated
public class StatAggregateTask extends AggregateJob {

    public StatAggregateTask(DashboardService dashboardService) {
        super(dashboardService);
    }
}
