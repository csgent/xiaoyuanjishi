package com.csu.loop.mapper;

import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

/**
 * t_appointment_slot 数据访问：按时段与自提点维护名额占用。
 *
 * <p>先确保名额行存在，再用 {@code booked = booked + 1 ... WHERE booked < 容量}
 * 这一条条件更新原子占用名额，避免并发预约超发。</p>
 */
public interface AppointmentSlotMapper {

    /**
     * 确保时段名额行存在；已存在时忽略冲突。
     *
     * @return 影响行数，0 表示行已存在
     */
    int ensureSlot(@Param("slotStart") LocalDateTime slotStart,
                   @Param("place") String place);

    /**
     * 原子占用一个名额。
     *
     * @return 影响行数，0 表示该时段已满
     */
    int tryBookSlot(@Param("slotStart") LocalDateTime slotStart,
                    @Param("place") String place,
                    @Param("capacity") int capacity);

    /**
     * 释放一个名额，取消或超时失效时调用，不会减到负数。
     */
    int releaseSlot(@Param("slotStart") LocalDateTime slotStart,
                    @Param("place") String place);
}