package com.csu.loop.vo;

/**
 * API-38 批量已读结果。
 */
public class MessageReadVO {

    /** 本次实际从未读变为已读的本人消息数。 */
    private int updated;
    /** 去重后的请求消息数；与 updated 的差值包含已读、不存在或不属于当前用户的 id。 */
    private int requested;

    public int getUpdated() {
        return updated;
    }

    public void setUpdated(int updated) {
        this.updated = updated;
    }

    public int getRequested() {
        return requested;
    }

    public void setRequested(int requested) {
        this.requested = requested;
    }
}
