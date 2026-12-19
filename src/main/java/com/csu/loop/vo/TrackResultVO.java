package com.csu.loop.vo;

import java.util.ArrayList;
import java.util.List;

/**
 * API-35 行为上报结果，Redis 异常时 tracked=false 而不是抛出异常。
 */
public class TrackResultVO {

    private Integer itemId;
    private String action;
    private String actionLabel;
    private boolean tracked;
    private List<String> tagNames = new ArrayList<>();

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

    public String getActionLabel() {
        return actionLabel;
    }

    public void setActionLabel(String actionLabel) {
        this.actionLabel = actionLabel;
    }

    public boolean isTracked() {
        return tracked;
    }

    public void setTracked(boolean tracked) {
        this.tracked = tracked;
    }

    public List<String> getTagNames() {
        return tagNames;
    }

    public void setTagNames(List<String> tagNames) {
        this.tagNames = tagNames;
    }
}
