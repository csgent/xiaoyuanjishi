package com.csu.loop.service;

import com.csu.loop.common.PageQuery;
import com.csu.loop.common.PageResult;
import com.csu.loop.vo.ActivityDetailVO;
import com.csu.loop.vo.ActivityJoinVO;
import com.csu.loop.vo.ActivityVO;

/**
 * 校园活动列表、详情与报名。
 */
public interface ActivityService {

    PageResult<ActivityVO> list(PageQuery query, Integer status, Integer clubId, String keyword);

    ActivityDetailVO detail(Integer activityId, Integer userId);

    ActivityJoinVO join(Integer activityId, Integer userId);

    /**
     * 结束/取消活动后清理名额键，并尽量将到期的活动状态回刷为已结束。
     */
    int cleanupEndedActivities();
}
