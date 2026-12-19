package com.csu.loop.service.impl;

import com.csu.loop.common.AppointmentStatus;
import com.csu.loop.common.OrderStatus;
import com.csu.loop.common.util.CreditRuleEngine;
import com.csu.loop.mapper.AppointmentMapper;
import com.csu.loop.mapper.AppointmentSlotMapper;
import com.csu.loop.mapper.OrderMapper;
import com.csu.loop.po.Appointment;
import com.csu.loop.po.Order;
import com.csu.loop.service.AppointmentExpiryService;
import com.csu.loop.service.CreditService;
import com.csu.loop.service.NotificationService;
import com.csu.loop.service.OrderService;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 预约超时实现：预约时段结束后 24 小时仍未核销，则预约失效、流转单违约关闭、
 * 未到场方（发起人）扣分并通知双方；物品由 OrderService 在同一事务内成对解锁。
 *
 * <p>每条预约使用独立的 REQUIRES_NEW 事务：单条数据异常只回滚该条，不会让整批
 * 扫描变成毒丸。预约先做 {@code status = 0} 条件更新，多实例同时扫描时只有一次
 * 会生效，避免重复扣分。</p>
 */
@Service
public class AppointmentExpiryServiceImpl implements AppointmentExpiryService {

    private static final Log LOG = LogFactory.getLog(AppointmentExpiryServiceImpl.class);

    private static final int SWEEP_BATCH = 200;
    private static final int VERIFY_GRACE_HOURS = 24;
    private static final String RULE_NO_SHOW = "NO_SHOW";
    private static final String TEMPLATE_ORDER_BREACH = "ORDER_BREACH";
    private static final String BREACH_REASON = "预约超时未核销";
    private static final String MESSAGE_NO_SHOW = "面交预约超时未核销 -10 分";

    private final AppointmentMapper appointmentMapper;
    private final AppointmentSlotMapper appointmentSlotMapper;
    private final OrderMapper orderMapper;
    private final OrderService orderService;
    private final CreditService creditService;
    private final NotificationService notificationService;
    private final TransactionTemplate transactionTemplate;
    private final CreditRuleEngine creditRuleEngine;

    public AppointmentExpiryServiceImpl(AppointmentMapper appointmentMapper,
                                        AppointmentSlotMapper appointmentSlotMapper,
                                        OrderMapper orderMapper,
                                        OrderService orderService,
                                        CreditService creditService,
                                        NotificationService notificationService,
                                        PlatformTransactionManager transactionManager,
                                        CreditRuleEngine creditRuleEngine) {
        this.appointmentMapper = appointmentMapper;
        this.appointmentSlotMapper = appointmentSlotMapper;
        this.orderMapper = orderMapper;
        this.orderService = orderService;
        this.creditService = creditService;
        this.notificationService = notificationService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.transactionTemplate.setPropagationBehavior(
                TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.creditRuleEngine = creditRuleEngine;
    }

    @Override
    public int sweepExpired() {
        LocalDateTime deadline = LocalDateTime.now().minusHours(VERIFY_GRACE_HOURS);
        List<Appointment> expired = appointmentMapper.selectExpired(deadline, SWEEP_BATCH);
        if (expired == null || expired.isEmpty()) {
            return 0;
        }
        int closed = 0;
        for (Appointment appointment : expired) {
            try {
                Boolean result = transactionTemplate.execute(status -> expireOne(appointment));
                if (Boolean.TRUE.equals(result)) {
                    closed++;
                }
            } catch (RuntimeException exception) {
                LOG.warn("关闭超时预约失败，appointmentId=" + appointment.getId(), exception);
            }
        }
        return closed;
    }

    /**
     * 在独立事务内关闭一条超时预约；返回 true 表示预约已置为失效。
     *
     * <p>待面交的流转单必须先走违约关单：关单内部会同步取消预约、释放时段并成对解锁物品，
     * 三步要么一起提交、要么一起回滚。关单失败时抛出异常回滚，预约保持待核销状态，
     * 由下一轮扫描重试，避免出现“预约已取消、流转单仍待面交、物品仍锁定”的半成功。</p>
     */
    private boolean expireOne(Appointment appointment) {
        Order order = orderMapper.selectById(appointment.getOrderId());
        if (order == null) {
            LOG.warn("超时预约对应的流转单不存在，appointmentId=" + appointment.getId());
            return cancelStaleAppointment(appointment);
        }
        if (Integer.valueOf(OrderStatus.MEETING).equals(order.getOrderStatus())) {
            if (!orderService.tryCloseAsBreach(order.getId(), BREACH_REASON)) {
                throw new IllegalStateException("关闭超时流转单失败，appointmentId="
                        + appointment.getId());
            }
            return penalizeNoShow(order);
        }
        if (isTerminal(order.getOrderStatus())) {
            LOG.warn("超时预约对应的流转单已终结，仅取消残留预约，appointmentId="
                    + appointment.getId() + "，orderStatus=" + order.getOrderStatus());
            return cancelStaleAppointment(appointment);
        }
        throw new IllegalStateException("超时预约对应的流转单状态异常，appointmentId="
                + appointment.getId() + "，orderStatus=" + order.getOrderStatus());
    }

    /**
     * 取消仍未核销的预约并释放时段；预约已被其他流程处理时返回 false，不重复释放名额。
     */
    private boolean cancelStaleAppointment(Appointment appointment) {
        if (appointmentMapper.updateStatus(appointment.getId(), AppointmentStatus.PENDING,
                AppointmentStatus.CANCELLED) != 1) {
            return false;
        }
        appointmentSlotMapper.releaseSlot(appointment.getSlotStart(), appointment.getPlace());
        return true;
    }

    /**
     * 违约关单成功后的扣分与通知；关单与扣分同事务，通知失败不影响已提交的违约状态。
     */
    private boolean penalizeNoShow(Order order) {
        creditService.change(order.getInitiatorId(), creditRuleEngine.delta(RULE_NO_SHOW),
                RULE_NO_SHOW, order.getOrderNo(), MESSAGE_NO_SHOW);

        Map<String, String> variables = new LinkedHashMap<>();
        variables.put("orderNo", order.getOrderNo());
        variables.put("reason", BREACH_REASON);
        notificationService.send(order.getInitiatorId(), TEMPLATE_ORDER_BREACH,
                order.getOrderNo(), variables);
        notificationService.send(order.getReceiverId(), TEMPLATE_ORDER_BREACH,
                order.getOrderNo(), variables);
        return true;
    }

    private static boolean isTerminal(Integer orderStatus) {
        return Integer.valueOf(OrderStatus.COMPLETED).equals(orderStatus)
                || Integer.valueOf(OrderStatus.CANCELLED).equals(orderStatus)
                || Integer.valueOf(OrderStatus.BREACH).equals(orderStatus);
    }
}
