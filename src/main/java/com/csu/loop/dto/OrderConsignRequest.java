package com.csu.loop.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotNull;

/**
 * 发起寄售的请求体。
 */
public class OrderConsignRequest {

    @JsonAlias({"target_item_id", "targetId"})
    @NotNull(message = "目标物品不能为空")
    private Integer targetItemId;

    public Integer getTargetItemId() {
        return targetItemId;
    }

    public void setTargetItemId(Integer targetItemId) {
        this.targetItemId = targetItemId;
    }
}
