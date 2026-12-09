package com.csu.loop.job;

import com.csu.loop.service.OrderService;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 流转单超时扫描（M03 追问②）：30 分钟未确认的待确认流转单自动取消。
 *
 * <p>每分钟触发一次，单批最多 200 条；取消动作复用 {@code OrderService.cancelExpired}，
 * 与人工取消走同一套 close + 成对解锁逻辑。重复执行时条件更新天然幂等。</p>
 */
@Component
public class OrderTimeoutJob {

    private static final Log LOG = LogFactory.getLog(OrderTimeoutJob.class);

    /** 未确认超时阈值（分钟）。 */
    private static final int TIMEOUT_MINUTES = 30;

    /** 单批最多处理条数。 */
    private static final int BATCH_LIMIT = 200;

    private final OrderService orderService;

    public OrderTimeoutJob(OrderService orderService) {
        this.orderService = orderService;
    }

    @Scheduled(fixedDelay = 60000L, initialDelay = 30000L)
    public void sweepExpiredOrders() {
        try {
            int closed = orderService.cancelExpired(TIMEOUT_MINUTES, BATCH_LIMIT);
            if (closed > 0 && LOG.isInfoEnabled()) {
                LOG.info("流转单超时扫描取消 " + closed + " 条待确认流转单");
            }
        } catch (RuntimeException exception) {
            LOG.warn("流转单超时扫描失败，等待下次触发", exception);
        }
    }
}