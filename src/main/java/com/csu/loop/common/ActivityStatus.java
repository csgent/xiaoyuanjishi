package com.csu.loop.common;

import java.time.LocalDateTime;

/**
 * 活动状态及报名窗口判断。
 */
public final class ActivityStatus {

    public static final int NOT_STARTED = 0;
    public static final int ONGOING = 1;
    public static final int ENDED = 2;
    public static final int CANCELLED = 3;

    private ActivityStatus() {
    }

    /**
     * 状态的中文说明。
     */
    public static String text(Integer status) {
        if (status == null) {
            return "未知";
        }
        switch (status) {
            case NOT_STARTED:
                return "未开始";
            case ONGOING:
                return "进行中";
            case ENDED:
                return "已结束";
            case CANCELLED:
                return "已取消";
            default:
                return "未知";
        }
    }

    /**
     * 已结束或已取消的活动不可报名。end_at 已过时即使状态尚未回刷也按已结束处理，
     * 避免定时任务尚未运行时继续占用名额。
     */
    public static boolean closed(Integer status, LocalDateTime endAt, LocalDateTime now) {
        if (status != null && (status == ENDED || status == CANCELLED)) {
            return true;
        }
        return endAt != null && now != null && !endAt.isAfter(now);
    }
}
