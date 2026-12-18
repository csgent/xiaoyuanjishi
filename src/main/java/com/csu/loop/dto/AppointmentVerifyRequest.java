package com.csu.loop.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;

/**
 * API-20 核销预约请求体。
 *
 * <p>核销码为一次性凭证；orderNo 与 orderId 可选，传入时要求与核销码
 * 对应的流转单一致，防止拿错单号核销。</p>
 */
public class AppointmentVerifyRequest {

    @JsonAlias({"verify_code", "code"})
    @NotBlank(message = "核销码不能为空")
    private String verifyCode;

    @JsonAlias({"order_no"})
    private String orderNo;

    @JsonAlias({"order_id"})
    private Integer orderId;

    public String getVerifyCode() {
        return verifyCode;
    }

    public void setVerifyCode(String verifyCode) {
        this.verifyCode = verifyCode;
    }

    public String getOrderNo() {
        return orderNo;
    }

    public void setOrderNo(String orderNo) {
        this.orderNo = orderNo;
    }

    public Integer getOrderId() {
        return orderId;
    }

    public void setOrderId(Integer orderId) {
        this.orderId = orderId;
    }
}
