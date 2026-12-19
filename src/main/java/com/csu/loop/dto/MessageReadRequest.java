package com.csu.loop.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * 批量标记消息已读的请求体（API-38）。
 */
public class MessageReadRequest {

    @JsonAlias({"messageIds", "message_ids"})
    @NotEmpty(message = "消息ID列表不能为空")
    @Size(max = 200, message = "单次最多标记200条消息")
    private List<@NotNull(message = "消息ID不能为空") @Positive(message = "消息ID必须为正整数") Integer> ids;

    public List<Integer> getIds() {
        return ids;
    }

    public void setIds(List<Integer> ids) {
        this.ids = ids;
    }
}
