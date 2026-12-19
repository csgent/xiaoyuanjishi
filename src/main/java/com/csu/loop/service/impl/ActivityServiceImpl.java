package com.csu.loop.service.impl;

import com.csu.loop.common.ActivityStatus;
import com.csu.loop.common.BusinessException;
import com.csu.loop.common.PageQuery;
import com.csu.loop.common.PageResult;
import com.csu.loop.common.ResultCode;
import com.csu.loop.common.cache.RedisKeyBuilder;
import com.csu.loop.common.cache.RedisSafeTemplate;
import com.csu.loop.mapper.ActivityJoinMapper;
import com.csu.loop.mapper.ActivityMapper;
import com.csu.loop.po.Activity;
import com.csu.loop.service.ActivityJoinTxService;
import com.csu.loop.service.ActivityService;
import com.csu.loop.vo.ActivityDetailVO;
import com.csu.loop.vo.ActivityJoinVO;
import com.csu.loop.vo.ActivityVO;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

/**
 * 活动列表、详情与报名实现。
 *
 * <p>有限名额报名先用一次原子 DECR 预占 Redis 名额，再在同一数据库事务内
 * 增加 joined 并写报名记录；数据库事务失败时回补 Redis。Redis 不可用时直接
 * 走带条件 UPDATE 的数据库事务，两条路径都只允许影响行数 1 的请求成功。</p>
 */
@Service
public class ActivityServiceImpl implements ActivityService {

    private static final Logger LOG = LoggerFactory.getLogger(ActivityServiceImpl.class);
    private static final Duration QUOTA_TTL = RedisKeyBuilder.ACTIVITY_QUOTA_TTL;
    private static final int CLEANUP_BATCH_SIZE = 200;

    private final ActivityMapper activityMapper;
    private final ActivityJoinMapper activityJoinMapper;
    private final ActivityJoinTxService activityJoinTxService;
    private final RedisSafeTemplate redisSafeTemplate;

    public ActivityServiceImpl(ActivityMapper activityMapper,
                               ActivityJoinMapper activityJoinMapper,
                               ActivityJoinTxService activityJoinTxService,
                               RedisSafeTemplate redisSafeTemplate) {
        this.activityMapper = activityMapper;
        this.activityJoinMapper = activityJoinMapper;
        this.activityJoinTxService = activityJoinTxService;
        this.redisSafeTemplate = redisSafeTemplate;
    }

    @Override
    public PageResult<ActivityVO> list(PageQuery query, Integer status, Integer clubId, String keyword) {
        PageQuery safeQuery = query == null ? new PageQuery() : query;
        String safeKeyword = keyword == null ? null : keyword.trim();
        long total = activityMapper.countPage(status, clubId, safeKeyword);
        List<Activity> rows = total == 0
                ? new ArrayList<>()
                : activityMapper.selectPage(status, clubId, safeKeyword,
                        safeQuery.getOffset(), safeQuery.getPageSize());
        List<ActivityVO> list = new ArrayList<>();
        for (Activity row : rows) {
            list.add(ActivityVO.from(row));
        }
        return new PageResult<>(total, safeQuery.getPageNum(), safeQuery.getPageSize(), list);
    }

    @Override
    public ActivityDetailVO detail(Integer activityId, Integer userId) {
        Activity activity = requireActivity(activityId);
        ActivityDetailVO vo = ActivityDetailVO.from(activity);
        vo.setHasJoined(userId != null
                && activityJoinMapper.countByActivityAndUser(activityId, userId) > 0);

        // 活动与物品之间没有关联表，不再把首页物品伪装成活动关联物品。
        vo.setItems(new ArrayList<>());
        return vo;
    }

    @Override
    public ActivityJoinVO join(Integer activityId, Integer userId) {
        if (userId == null) {
            throw new IllegalArgumentException("userId 不能为空");
        }
        Activity activity = requireActivity(activityId);
        if (ActivityStatus.closed(activity.getStatus(), activity.getEndAt(), LocalDateTime.now())) {
            throw new BusinessException(ResultCode.ACTIVITY_ENDED);
        }
        if (activityJoinMapper.countByActivityAndUser(activityId, userId) > 0) {
            throw new BusinessException(ResultCode.ACTIVITY_ALREADY_JOINED);
        }

        int quota = activity.getQuota() == null ? 0 : activity.getQuota();
        if (quota > 0 && !redisSafeTemplate.isDegraded()) {
            ActivityJoinVO redisResult = joinWithRedis(activity, userId, quota);
            if (redisResult != null) {
                return redisResult;
            }
        }
        return joinWithDatabase(activityId, userId);
    }

    /**
     * 返回 null 表示 Redis 不可用，已经降级到数据库路径。
     */
    private ActivityJoinVO joinWithRedis(Activity activity, Integer userId, int quota) {
        Integer activityId = activity.getId();
        String quotaKey = RedisKeyBuilder.quota(activityId);
        int joined = activity.getJoined() == null ? 0 : activity.getJoined();
        int remaining = Math.max(0, quota - joined);
        Boolean initialized = redisSafeTemplate.setIfAbsent(
                quotaKey, String.valueOf(remaining), QUOTA_TTL);
        if (initialized == null) {
            return null;
        }
        Long left = redisSafeTemplate.decr(quotaKey, QUOTA_TTL);
        if (left == null) {
            // 初值已写入但扣减结果未知：尽力删除，避免用旧初值继续放号。
            if (Boolean.TRUE.equals(initialized)) {
                redisSafeTemplate.delete(quotaKey);
            }
            return null;
        }
        if (left < 0) {
            redisSafeTemplate.incr(quotaKey, QUOTA_TTL);
            throw new BusinessException(ResultCode.ACTIVITY_FULL);
        }

        boolean joinedInDb;
        try {
            joinedInDb = activityJoinTxService.joinByDatabase(activityId, userId);
        } catch (DuplicateKeyException duplicate) {
            restoreRedisQuota(quotaKey);
            throw new BusinessException(ResultCode.ACTIVITY_ALREADY_JOINED);
        } catch (RuntimeException exception) {
            restoreRedisQuota(quotaKey);
            throw exception;
        }
        if (!joinedInDb) {
            restoreRedisQuota(quotaKey);
            throw new BusinessException(ResultCode.ACTIVITY_FULL);
        }
        return joinedVO(activityId);
    }

    private ActivityJoinVO joinWithDatabase(Integer activityId, Integer userId) {
        boolean joinedInDb;
        try {
            joinedInDb = activityJoinTxService.joinByDatabase(activityId, userId);
        } catch (DuplicateKeyException duplicate) {
            throw new BusinessException(ResultCode.ACTIVITY_ALREADY_JOINED);
        }
        if (!joinedInDb) {
            throw new BusinessException(ResultCode.ACTIVITY_FULL);
        }
        return joinedVO(activityId);
    }

    private void restoreRedisQuota(String quotaKey) {
        Long restored = redisSafeTemplate.incr(quotaKey, QUOTA_TTL);
        if (restored == null) {
            LOG.error("活动名额回补失败，key={}；后续请求将降级到数据库路径", quotaKey);
        }
    }

    private ActivityJoinVO joinedVO(Integer activityId) {
        ActivityJoinVO vo = new ActivityJoinVO();
        vo.setActivityId(activityId);
        vo.setJoined(true);
        vo.setMessage("报名成功");
        return vo;
    }

    private Activity requireActivity(Integer activityId) {
        Activity activity = activityId == null ? null : activityMapper.selectById(activityId);
        if (activity == null) {
            throw new BusinessException(ResultCode.ACTIVITY_NOT_FOUND);
        }
        return activity;
    }

    @Override
    public int cleanupEndedActivities() {
        int cleaned = 0;
        int afterId = 0;
        while (true) {
            List<Integer> ids = activityMapper.selectEndedIds(afterId, CLEANUP_BATCH_SIZE);
            if (ids == null || ids.isEmpty()) {
                break;
            }
            for (Integer id : ids) {
                activityMapper.markEnded(id);
            }
            if (!redisSafeTemplate.isDegraded()) {
                for (Integer id : ids) {
                    redisSafeTemplate.delete(RedisKeyBuilder.quota(id));
                    if (redisSafeTemplate.isDegraded()) {
                        LOG.warn("清理活动名额键时 Redis 不可用，activityId={}，下轮继续", id);
                        break;
                    }
                    cleaned++;
                }
            }
            if (ids.size() < CLEANUP_BATCH_SIZE) {
                break;
            }
            afterId = ids.get(ids.size() - 1);
        }
        return cleaned;
    }
}
