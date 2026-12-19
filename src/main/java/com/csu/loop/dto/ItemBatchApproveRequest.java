package com.csu.loop.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * 管理员批量通过请求。
 */
public class ItemBatchApproveRequest {

    @NotEmpty(message = "物品编号不能为空")
    @Size(max = 100, message = "单次批量最多审核100条")
    private List<Integer> itemIds;

    @Size(max = 255, message = "审核理由不能超过255字")
    private String reason;

    public List<Integer> getItemIds() {
        return itemIds;
    }

    public void setItemIds(List<Integer> itemIds) {
        this.itemIds = itemIds;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
