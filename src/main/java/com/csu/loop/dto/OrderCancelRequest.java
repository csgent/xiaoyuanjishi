package com.csu.loop.dto;

import com.fasterxml.jackson.annotation.JsonAlias;

/**
 * 取消流转单的请求体。
 */
public class OrderCancelRequest {

    @JsonAlias({"end_reason", "endReason"})
    private String reason;

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}