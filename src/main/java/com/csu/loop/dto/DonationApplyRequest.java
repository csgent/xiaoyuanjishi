package com.csu.loop.dto;

import com.fasterxml.jackson.annotation.JsonAlias;

/**
 * 提交捐赠申请的请求体（API-23）。
 */
public class DonationApplyRequest {

    @JsonAlias({"item_id", "itemId"})
    private Integer itemId;

    @JsonAlias({"club_id", "clubId"})
    private Integer clubId;

    public Integer getItemId() {
        return itemId;
    }

    public void setItemId(Integer itemId) {
        this.itemId = itemId;
    }

    public Integer getClubId() {
        return clubId;
    }

    public void setClubId(Integer clubId) {
        this.clubId = clubId;
    }
}
