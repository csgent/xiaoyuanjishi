package com.csu.loop.mapper;

import com.csu.loop.po.ActivityJoin;
import org.apache.ibatis.annotations.Param;

/**
 * 活动报名记录数据访问。
 */
public interface ActivityJoinMapper {

    int insert(ActivityJoin record);

    int countByActivityAndUser(@Param("activityId") Integer activityId,
                               @Param("userId") Integer userId);
}
