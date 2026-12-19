package com.csu.loop.service.impl;

import com.csu.loop.mapper.ActivityJoinMapper;
import com.csu.loop.mapper.ActivityMapper;
import com.csu.loop.po.ActivityJoin;
import com.csu.loop.service.ActivityJoinTxService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 报名数据库写入事务实现。
 */
@Service
public class ActivityJoinTxServiceImpl implements ActivityJoinTxService {

    private final ActivityMapper activityMapper;
    private final ActivityJoinMapper activityJoinMapper;

    public ActivityJoinTxServiceImpl(ActivityMapper activityMapper,
                                     ActivityJoinMapper activityJoinMapper) {
        this.activityMapper = activityMapper;
        this.activityJoinMapper = activityJoinMapper;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean joinByDatabase(Integer activityId, Integer userId) {
        int updated = activityMapper.reserveQuota(activityId);
        if (updated != 1) {
            return false;
        }
        ActivityJoin record = new ActivityJoin();
        record.setActivityId(activityId);
        record.setUserId(userId);
        activityJoinMapper.insert(record);
        return true;
    }
}
