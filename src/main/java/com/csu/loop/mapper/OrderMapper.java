package com.csu.loop.mapper;

import com.csu.loop.common.PageQuery;
import com.csu.loop.po.Order;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * t_order 数据访问。
 */
public interface OrderMapper {

    /**
     * 按主键查询。
     */
    Order selectById(@Param("id") Integer id);

    /**
     * 按主键查询并加行锁，用于创建预约时串行化同一流转单的并发操作。
     */
    Order selectByIdForUpdate(@Param("id") Integer id);

    /**
     * 按主键批量查询。
     */
    List<Order> selectByIds(@Param("ids") List<Integer> ids);

    /**
     * 完成面交流转：仅待面交流转单可置为已完成，并记录完成时间。
     *
     * @return 影响行数，0 表示状态已变化或记录不存在
     */
    int complete(@Param("id") Integer id);

    /**
     * 按流转单号查询。
     */
    Order selectByOrderNo(@Param("orderNo") String orderNo);

    /**
     * 条件更新状态，仅当当前状态等于 fromStatus 时更新。
     *
     * @return 影响行数，0 表示状态已变化或记录不存在
     */
    int updateStatus(@Param("id") Integer id,
                     @Param("fromStatus") Integer fromStatus,
                     @Param("toStatus") Integer toStatus);

    /**
     * 分页查询，按主键倒序。
     */
    List<Order> selectPage(@Param("query") PageQuery query);

    /**
     * 分页总数。
     */
    long countPage();

    /**
     * 统计物品参与中的流转单数量（待确认、已确认、待面交）。
     */
    int countOngoingByItemId(@Param("itemId") Integer itemId);

    /**
     * 新增流转单，回填主键。
     */
    int insert(Order order);

    /**
     * 查询指定前缀下最大的流转单号并加锁，用于生成当日流水号。
     */
    String selectLatestOrderNo(@Param("prefix") String prefix);

    /**
     * 查询创建时间早于阈值的待确认流转单，供超时自动取消任务批量关闭。
     */
    List<Order> selectExpired(@Param("deadline") LocalDateTime deadline,
                              @Param("limit") int limit);

    /**
     * 条件关闭流转单：仅当当前状态在允许集合内时更新状态、结束原因与结束时间。
     */
    int close(@Param("id") Integer id,
              @Param("toStatus") Integer toStatus,
              @Param("fromStatuses") List<Integer> fromStatuses,
              @Param("endReason") String endReason);

    /**
     * 我的流转单分页：本人作为发起方或接收方。
     */
    List<Order> selectMine(@Param("userId") Integer userId,
                           @Param("status") Integer status,
                           @Param("offset") long offset,
                           @Param("pageSize") int pageSize);

    /**
     * 我的流转单总数。
     */
    long countMine(@Param("userId") Integer userId,
                   @Param("status") Integer status);
}
