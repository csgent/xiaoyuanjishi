package com.csu.loop.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.Size;

/**
 * 取消流转单的请求体。
 */
public class OrderCancelRequest {

    @JsonAlias({"end_reason", "endReason"})
    @Size(max = 255, message = "取消原因不能超过 255 个字")
    private String reason;

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
