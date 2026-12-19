package com.csu.loop.mapper;

import com.csu.loop.po.Activity;
import java.util.List;
import org.apache.ibatis.annotations.Param;

/**
 * 活动数据访问。
 */
public interface ActivityMapper {

    Activity selectById(Integer id);

    List<Activity> selectPage(@Param("status") Integer status,
                              @Param("clubId") Integer clubId,
                              @Param("keyword") String keyword,
                              @Param("offset") long offset,
                              @Param("pageSize") int pageSize);

    long countPage(@Param("status") Integer status,
                   @Param("clubId") Integer clubId,
                   @Param("keyword") String keyword);

    /**
     * 原子占用一个名额；quota=0 为不限名额。影响行数为 1 才算成功。
     */
    int reserveQuota(Integer id);

    /**
     * 报名记录写库失败后回补数据库名额。
     */
    int releaseQuota(Integer id);

    /**
     * 到结束时间仍为未开始/进行中的活动统一标记为已结束。
     */
    int markEnded(Integer id);

    /**
     * 待清理 Redis 名额键的活动：已结束、已取消或 end_at 已到。
     */
    List<Integer> selectEndedIds(@Param("afterId") int afterId, @Param("limit") int limit);
}
