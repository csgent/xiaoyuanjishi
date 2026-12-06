package com.csu.loop.dto;

/**
 * 上下架请求体。
 */
public class ItemStatusRequest {

    /** 目标状态，只接受 1（上架）或 3（下架）。 */
    private Integer status;

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }
}