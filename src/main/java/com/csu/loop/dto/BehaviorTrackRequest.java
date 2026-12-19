package com.csu.loop.dto;

import com.fasterxml.jackson.annotation.JsonAlias;

/**
 * API-35 行为上报请求。
 */
public class BehaviorTrackRequest {

    @JsonAlias({"item_id", "id"})
    private Integer itemId;

    @JsonAlias({"type", "behavior"})
    private String action;

    public Integer getItemId() {
        return itemId;
    }

    public void setItemId(Integer itemId) {
        this.itemId = itemId;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }
}
