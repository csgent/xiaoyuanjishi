package com.csu.loop.job;

import com.csu.loop.service.AppointmentExpiryService;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 预约超时定时扫描：每分钟触发一次，关闭时段结束超过 24 小时仍未核销的预约。
 *
 * <p>扫描失败只记录日志，等待下一次触发；数据库条件更新保证多实例重复扫描
 * 也不会重复关闭或重复扣分。</p>
 */
@Component
public class AppointmentTimeoutJob {

    private static final Log LOG = LogFactory.getLog(AppointmentTimeoutJob.class);

    private final AppointmentExpiryService appointmentExpiryService;

    public AppointmentTimeoutJob(AppointmentExpiryService appointmentExpiryService) {
        this.appointmentExpiryService = appointmentExpiryService;
    }

    @Scheduled(fixedDelay = 60000L, initialDelay = 15000L)
    public void sweepExpiredAppointments() {
        try {
            int closed = appointmentExpiryService.sweepExpired();
            if (closed > 0 && LOG.isInfoEnabled()) {
                LOG.info("预约超时扫描关闭 " + closed + " 条待核销预约");
            }
        } catch (RuntimeException exception) {
            LOG.warn("预约超时扫描失败，等待下次触发", exception);
        }
    }
}