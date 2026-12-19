package com.csu.loop.mapper;

import com.csu.loop.po.Review;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

/**
 * t_review 数据访问。
 */
public interface ReviewMapper {

    /**
     * 同一流转单必须且只能由一方评价一次。
     */
    Review selectByOrderAndFrom(@Param("orderId") Integer orderId,
                                @Param("fromUserId") Integer fromUserId);

    /**
     * 新增评价，回填自增主键。组合唯一索引 uk_order_from 兜底并发重复提交。
     */
    int insert(Review review);

    /**
     * 同一对用户在时间窗口内（双向任一方为评价人）的评价条数，用于防刷判断。
     */
    int countRecentPairReviews(@Param("userId") Integer userId,
                               @Param("otherUserId") Integer otherUserId,
                               @Param("cutoff") LocalDateTime cutoff);
}
