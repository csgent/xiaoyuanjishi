package com.csu.loop.dto;

import com.fasterxml.jackson.annotation.JsonAlias;

/**
 * API-19 创建面交预约请求体。
 *
 * <p>时间字段使用字符串，兼容 {@code yyyy-MM-dd HH:mm[:ss]} 与 ISO
 * {@code yyyy-MM-ddTHH:mm[:ss]} 两种写法，由 Service 统一解析。</p>
 */
public class AppointmentCreateRequest {

    @JsonAlias({"order_id"})
    private Integer orderId;

    @JsonAlias({"slot_start"})
    private String slotStart;

    @JsonAlias({"slot_end"})
    private String slotEnd;

    private String place;

    public Integer getOrderId() {
        return orderId;
    }

    public void setOrderId(Integer orderId) {
        this.orderId = orderId;
    }

    public String getSlotStart() {
        return slotStart;
    }

    public void setSlotStart(String slotStart) {
        this.slotStart = slotStart;
    }

    public String getSlotEnd() {
        return slotEnd;
    }

    public void setSlotEnd(String slotEnd) {
        this.slotEnd = slotEnd;
    }

    public String getPlace() {
        return place;
    }

    public void setPlace(String place) {
        this.place = place;
    }
}