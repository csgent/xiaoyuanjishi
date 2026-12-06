package com.csu.loop.service;

/**
 * 预约超时服务：扫描已过核销宽限期的待核销预约并自动关闭。
 */
public interface AppointmentExpiryService {

    /**
     * 扫描并关闭已超时的预约，每条记录独立完成预约失效、流转单违约关闭、
     * 扣分与通知。可被定时任务、我的预约查询与核销流程重复调用。
     *
     * @return 本次关闭的预约条数
     */
    int sweepExpired();
}