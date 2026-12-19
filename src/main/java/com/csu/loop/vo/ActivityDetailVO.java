package com.csu.loop.vo;

import com.csu.loop.po.Activity;
import java.util.ArrayList;
import java.util.List;

/**
 * 活动详情：活动信息与带活动标识的物品流。
 */
public class ActivityDetailVO extends ActivityVO {

    private Boolean hasJoined;
    private List<ActivityItemVO> items = new ArrayList<>();

    public static ActivityDetailVO from(Activity activity) {
        ActivityDetailVO vo = new ActivityDetailVO();
        ActivityVO.copy(activity, vo);
        if (vo.getQuota() == null) {
            vo.setQuota(0);
        }
        if (vo.getJoined() == null) {
            vo.setJoined(0);
        }
        boolean unlimited = vo.getQuota() <= 0;
        vo.setUnlimited(unlimited);
        vo.setRemaining(unlimited ? null : Math.max(0, vo.getQuota() - vo.getJoined()));
        vo.setHasJoined(false);
        return vo;
    }

    public Boolean getHasJoined() { return hasJoined; }
    public void setHasJoined(Boolean hasJoined) { this.hasJoined = hasJoined; }
    public List<ActivityItemVO> getItems() { return items; }
    public void setItems(List<ActivityItemVO> items) {
        this.items = items == null ? new ArrayList<>() : items;
    }
}
