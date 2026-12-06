package com.csu.loop.service.impl;

import com.csu.loop.mapper.AppointmentSlotMapper;
import com.csu.loop.service.AppointmentSlotService;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 名额行初始化实现：用独立事务执行 INSERT IGNORE，提交后预约事务再做条件更新。
 */
@Service
public class AppointmentSlotServiceImpl implements AppointmentSlotService {

    private final AppointmentSlotMapper appointmentSlotMapper;

    public AppointmentSlotServiceImpl(AppointmentSlotMapper appointmentSlotMapper) {
        this.appointmentSlotMapper = appointmentSlotMapper;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void ensureSlot(LocalDateTime slotStart, String place) {
        appointmentSlotMapper.ensureSlot(slotStart, place);
    }
}