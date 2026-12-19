package com.csu.loop.job;

import com.csu.loop.service.ActivityService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 定期把已到期活动标记为已结束，并清理其 Redis 名额键。
 */
@Component
public class ActivityQuotaCleanupJob {

    private static final Logger LOG = LoggerFactory.getLogger(ActivityQuotaCleanupJob.class);

    private final ActivityService activityService;

    public ActivityQuotaCleanupJob(ActivityService activityService) {
        this.activityService = activityService;
    }

    @Scheduled(fixedDelay = 60000L, initialDelay = 15000L)
    public void cleanup() {
        try {
            int cleaned = activityService.cleanupEndedActivities();
            if (cleaned > 0) {
                LOG.info("已清理 {} 个活动的 Redis 名额键", cleaned);
            }
        } catch (RuntimeException exception) {
            LOG.warn("清理活动名额键失败，下轮重试: {}", exception.getMessage());
        }
    }
}
