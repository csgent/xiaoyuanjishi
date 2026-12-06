package com.csu.loop.mapper;

import com.csu.loop.po.Appointment;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * t_appointment 数据访问。
 *
 * <p>核销、取消与超时失效全部使用条件更新，保证同一预约只会被处理一次。</p>
 */
public interface AppointmentMapper {

    /**
     * 按主键查询。
     */
    Appointment selectById(@Param("id") Integer id);

    /**
     * 按核销码查询，核销码在全表唯一。
     */
    Appointment selectByVerifyCode(@Param("verifyCode") String verifyCode);

    /**
     * 按流转单查询，一张流转单最多一条预约。
     */
    Appointment selectByOrderId(@Param("orderId") Integer orderId);

    /**
     * 新增预约，回填自增主键。
     */
    int insert(Appointment appointment);

    /**
     * 条件更新状态，仅当当前状态等于 fromStatus 时更新。
     *
     * @return 影响行数，0 表示状态已变化或记录不存在
     */
    int updateStatus(@Param("id") Integer id,
                     @Param("fromStatus") Integer fromStatus,
                     @Param("toStatus") Integer toStatus);

    /**
     * 查询截止时间之前结束且仍待核销的预约，供定时扫描与读取时惰性校验使用。
     */
    List<Appointment> selectExpired(@Param("deadline") LocalDateTime deadline,
                                    @Param("limit") int limit);

    /**
     * 我的预约分页：本人作为流转单发起方或接收方。
     */
    List<Appointment> selectMine(@Param("userId") Integer userId,
                                 @Param("status") Integer status,
                                 @Param("offset") long offset,
                                 @Param("pageSize") int pageSize);

    /**
     * 我的预约总数。
     */
    long countMine(@Param("userId") Integer userId,
                   @Param("status") Integer status);
}