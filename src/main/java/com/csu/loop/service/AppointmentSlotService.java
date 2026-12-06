package com.csu.loop.service;

import java.time.LocalDateTime;

/**
 * 面交时段名额初始化服务。
 *
 * <p>名额行必须在预约事务之外单独提交：若与名额占用放在同一事务，多个首次
 * 预约同一时段的请求会因唯一键检查与更新锁升级互相等待而触发死锁。</p>
 */
public interface AppointmentSlotService {

    /**
     * 确保 (slot_start, place) 名额行存在，已存在时忽略。
     */
    void ensureSlot(LocalDateTime slotStart, String place);
}