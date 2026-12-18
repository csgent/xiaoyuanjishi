package com.csu.loop.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * API-19 创建面交预约请求体。
 *
 * <p>时间字段使用字符串，兼容 {@code yyyy-MM-dd HH:mm[:ss]} 与 ISO
 * {@code yyyy-MM-ddTHH:mm[:ss]} 两种写法，由 Service 统一解析。</p>
 */
public class AppointmentCreateRequest {

    @JsonAlias({"order_id"})
    @NotNull(message = "流转单id不能为空")
    private Integer orderId;

    @JsonAlias({"slot_start"})
    @NotBlank(message = "预约开始时间不能为空")
    private String slotStart;

    @JsonAlias({"slot_end"})
    @NotBlank(message = "预约结束时间不能为空")
    private String slotEnd;

    @NotBlank(message = "面交地点不能为空")
    @Size(max = 50, message = "面交地点不能超过 50 个字符")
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
