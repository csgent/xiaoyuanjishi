package com.csu.loop.dto;

import com.fasterxml.jackson.annotation.JsonAlias;

/**
 * 发起交换的请求体。
 */
public class OrderExchangeRequest {

    @JsonAlias({"target_item_id", "targetId"})
    private Integer targetItemId;

    @JsonAlias({"my_item_id", "myItemId"})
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