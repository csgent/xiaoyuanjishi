package com.csu.loop.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotNull;

/**
 * 发起交换的请求体。
 */
public class OrderExchangeRequest {

    @JsonAlias({"target_item_id", "targetId"})
    @NotNull(message = "目标物品不能为空")
    private Integer targetItemId;

    @JsonAlias({"my_item_id", "myItemId"})
    @NotNull(message = "我的物品不能为空")
    private Integer myItemId;

    public Integer getTargetItemId() {
        return targetItemId;
    }

    public void setTargetItemId(Integer targetItemId) {
        this.targetItemId = targetItemId;
    }

    public Integer getMyItemId() {
        return myItemId;
    }

    public void setMyItemId(Integer myItemId) {
        this.myItemId = myItemId;
    }
}
