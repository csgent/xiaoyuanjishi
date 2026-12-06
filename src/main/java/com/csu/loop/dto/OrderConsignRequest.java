package com.csu.loop.dto;

import com.fasterxml.jackson.annotation.JsonAlias;

/**
 * 发起寄售的请求体。
 */
public class OrderConsignRequest {

    @JsonAlias({"target_item_id", "targetId"})
    private Integer targetItemId;

    public Integer getTargetItemId() {
        return targetItemId;
    }

    public void setTargetItemId(Integer targetItemId) {
        this.targetItemId = targetItemId;
    }
}