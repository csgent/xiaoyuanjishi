package com.csu.loop.service.impl;

import com.csu.loop.common.AppointmentStatus;
import com.csu.loop.common.BusinessException;
import com.csu.loop.common.ItemStatus;
import com.csu.loop.common.OrderStatus;
import com.csu.loop.common.PageQuery;
import com.csu.loop.common.PageResult;
import com.csu.loop.common.ResultCode;
import com.csu.loop.common.SessionKeys;
import com.csu.loop.common.OrderMode;
import com.csu.loop.common.TradeMode;
import com.csu.loop.common.util.OrderNoGenerator;
import com.csu.loop.dto.OrderConsignRequest;
import com.csu.loop.dto.OrderExchangeRequest;
import com.csu.loop.mapper.AppointmentMapper;
import com.csu.loop.mapper.AppointmentSlotMapper;
import com.csu.loop.mapper.ItemMapper;
import com.csu.loop.mapper.OrderMapper;
import com.csu.loop.po.Appointment;
import com.csu.loop.po.Item;
import com.csu.loop.po.Order;
import com.csu.loop.service.NotificationService;
import com.csu.loop.service.OrderService;
import com.csu.loop.vo.OrderVO;
import jakarta.servlet.http.HttpSession;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 双模式流转服务实现。
 *
 * <p>物品锁定、解锁与流转单状态变更全部使用条件更新；交换先锁目标物品再锁本人
 * 换出物品，任一步失败抛出业务异常，由事务整体回滚。</p>
 */
@Service
public class OrderServiceImpl implements OrderService {

    private static final Log LOG = LogFactory.getLog(OrderServiceImpl.class);
    private static final String TEMPLATE_ORDER_CONFIRMED = "ORDER_CONFIRMED";
    private static final int MY_PAGE_SIZE = 12;
    private static final int ORDER_NO_RETRY = 3;
    private static final int END_REASON_MAX_LENGTH = 255;
    private static final String DEFAULT_CANCEL_REASON = "用户主动取消";
    private static final String DEFAULT_BREACH_REASON = "流转超时或违约关闭";
    private static final String TIMEOUT_CANCEL_REASON = "超时未确认，系统自动取消";
    private static final List<Integer> TIMEOUT_CANCEL_STATUSES =
            Collections.singletonList(OrderStatus.PENDING);
    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static final List<Integer> CANCELABLE_STATUSES = Arrays.asList(
            OrderStatus.PENDING, OrderStatus.CONFIRMED, OrderStatus.MEETING);
    private static final List<Integer> BREACHABLE_STATUSES = Arrays.asList(
            OrderStatus.MEETING);

    private final OrderMapper orderMapper;
    private final ItemMapper itemMapper;
    private final AppointmentMapper appointmentMapper;
    private final AppointmentSlotMapper appointmentSlotMapper;
    private final OrderNoGenerator orderNoGenerator;
    private final NotificationService notificationService;
    private final PlatformTransactionManager transactionManager;

    public OrderServiceImpl(OrderMapper orderMapper,
                            ItemMapper itemMapper,
                            AppointmentMapper appointmentMapper,
                            AppointmentSlotMapper appointmentSlotMapper,
                            OrderNoGenerator orderNoGenerator,
                            NotificationService notificationService,
                            PlatformTransactionManager transactionManager) {
        this.orderMapper = orderMapper;
        this.itemMapper = itemMapper;
        this.appointmentMapper = appointmentMapper;
        this.appointmentSlotMapper = appointmentSlotMapper;
        this.orderNoGenerator = orderNoGenerator;
        this.notificationService = notificationService;
        this.transactionManager = transactionManager;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrderVO exchange(HttpSession session, OrderExchangeRequest request) {
        Integer userId = requireUserId(session);
        if (request == null) {
            throw param("请求体不能为空");
        }
        Integer targetItemId = request.getTargetItemId();
        Integer myItemId = request.getMyItemId();
        if (targetItemId == null || myItemId == null) {
            throw param("目标物品和我的物品不能为空");
        }
        if (targetItemId.equals(myItemId)) {
            throw new BusinessException(ResultCode.ORDER_SELF_INVITE, "不能用自己的同一件物品发起交换");
        }

        Item targetItem = requireVisibleItem(targetItemId);
        Item myItem = requireVisibleItem(myItemId);
        if (userId.equals(targetItem.getOwnerId())) {
            throw new BusinessException(ResultCode.ORDER_SELF_INVITE, "不能对自己的物品发起流转");
        }
        if (!userId.equals(myItem.getOwnerId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "只能使用自己发布的物品发起交换");
        }
        if (!TradeMode.EXCHANGE.equals(targetItem.getTradeMode())) {
            throw new BusinessException(ResultCode.ITEM_STATUS_INVALID, "目标物品不是交换模式");
        }
        if (!TradeMode.EXCHANGE.equals(myItem.getTradeMode())) {
            throw new BusinessException(ResultCode.ITEM_STATUS_INVALID, "换出物品不是交换模式");
        }
        requireOnSale(targetItem);
        requireOnSale(myItem);

        lockItem(targetItemId);
        lockItem(myItemId);

        Order order = new Order();
        order.setMode(OrderMode.EXCHANGE);
        order.setInitiatorId(userId);
        order.setReceiverId(targetItem.getOwnerId());
        order.setMyItemId(myItemId);
        order.setTargetItemId(targetItemId);
        order.setOrderStatus(OrderStatus.PENDING);
        insertOrder(order, true);

        Order saved = orderMapper.selectById(order.getId());
        return toVO(saved == null ? order : saved, targetItem, myItem, userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrderVO consign(HttpSession session, OrderConsignRequest request) {
        Integer userId = requireUserId(session);
        if (request == null) {
            throw param("请求体不能为空");
        }
        Integer targetItemId = request.getTargetItemId();
        if (targetItemId == null) {
            throw param("目标物品不能为空");
        }

        Item targetItem = requireVisibleItem(targetItemId);
        if (userId.equals(targetItem.getOwnerId())) {
            throw new BusinessException(ResultCode.ORDER_SELF_INVITE, "不能对自己的物品发起流转");
        }
        if (!TradeMode.CONSIGN.equals(targetItem.getTradeMode())) {
            throw new BusinessException(ResultCode.ITEM_STATUS_INVALID, "目标物品不是寄售模式");
        }
        requireOnSale(targetItem);

        lockItem(targetItemId);

        Order order = new Order();
        order.setMode(OrderMode.CONSIGN);
        order.setInitiatorId(userId);
        order.setReceiverId(targetItem.getOwnerId());
        order.setMyItemId(null);
        order.setTargetItemId(targetItemId);
        order.setOrderStatus(OrderStatus.PENDING);
        insertOrder(order, false);

        Order saved = orderMapper.selectById(order.getId());
        return toVO(saved == null ? order : saved, targetItem, null, userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirm(HttpSession session, Integer orderId) {
        Integer userId = requireUserId(session);
        Order order = requireOrder(orderId);
        if (!userId.equals(order.getReceiverId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "只有接收方可以确认流转单");
        }
        if (!OrderStatus.isAllowed(order.getOrderStatus(), OrderStatus.CONFIRMED)) {
            throw statusInvalid();
        }
        int rows = orderMapper.updateStatus(orderId, OrderStatus.PENDING, OrderStatus.CONFIRMED);
        if (rows != 1) {
            throw statusInvalid("流转单状态已变化，请刷新后重试");
        }
        try {
            notificationService.send(order.getInitiatorId(), TEMPLATE_ORDER_CONFIRMED,
                    order.getOrderNo(), Collections.singletonMap("orderNo", order.getOrderNo()));
        } catch (RuntimeException exception) {
            // 通知写库失败不能回滚已确认的流转单，也不影响确认接口返回成功。
            LOG.warn("流转单确认通知发送失败，orderId=" + orderId, exception);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(HttpSession session, Integer orderId, String reason) {
        Integer userId = requireUserId(session);
        Order order = requireOrder(orderId);
        requireParticipant(userId, order);
        if (!OrderStatus.isAllowed(order.getOrderStatus(), OrderStatus.CANCELLED)) {
            throw statusInvalid();
        }
        String endReason = normalizeEndReason(reason);
        int rows = orderMapper.close(
                orderId, OrderStatus.CANCELLED, CANCELABLE_STATUSES, endReason);
        if (rows != 1) {
            throw statusInvalid("流转单状态已变化，请刷新后重试");
        }
        releaseItems(order);
        cancelPendingAppointment(orderId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void closeAsBreach(Integer orderId, String reason) {
        if (!tryCloseAsBreach(orderId, reason)) {
            throw statusInvalid("流转单状态已变化，请刷新后重试");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean tryCloseAsBreach(Integer orderId, String reason) {
        Order order = requireOrder(orderId);
        if (!OrderStatus.isAllowed(order.getOrderStatus(), OrderStatus.BREACH)) {
            return false;
        }
        String endReason = normalizeEndReason(reason, DEFAULT_BREACH_REASON);
        int rows = orderMapper.close(
                orderId, OrderStatus.BREACH, BREACHABLE_STATUSES, endReason);
        if (rows != 1) {
            return false;
        }
        releaseItems(order);
        cancelPendingAppointment(orderId);
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void complete(Integer orderId) {
        Order order = requireOrder(orderId);
        if (!OrderStatus.isAllowed(order.getOrderStatus(), OrderStatus.COMPLETED)) {
            throw statusInvalid();
        }
        int rows = orderMapper.complete(orderId);
        if (rows != 1) {
            throw statusInvalid("流转单状态已变化，请刷新后重试");
        }
        closeItems(order);
    }

    /**
     * 每条超时流转单使用独立的 REQUIRES_NEW 事务：单条异常只回滚该条并记日志，不影响同批其他记录。
     */
    @Override
    public int cancelExpired(int timeoutMinutes, int limit) {
        if (timeoutMinutes <= 0 || limit <= 0) {
            return 0;
        }
        List<Order> expired = orderMapper.selectExpired(
                LocalDateTime.now().minusMinutes(timeoutMinutes), limit);
        if (expired == null || expired.isEmpty()) {
            return 0;
        }
        TransactionTemplate timeoutTemplate = new TransactionTemplate(transactionManager);
        timeoutTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        int closed = 0;
        for (Order order : expired) {
            try {
                Boolean result = timeoutTemplate.execute(status -> cancelOneExpired(order));
                if (Boolean.TRUE.equals(result)) {
                    closed++;
                }
            } catch (RuntimeException exception) {
                LOG.warn("关闭超时流转单失败，orderId=" + order.getId(), exception);
            }
        }
        return closed;
    }

    /**
     * 在独立事务内关闭一条超时未确认的流转单；返回 true 表示本次确实关闭成功。
     */
    private boolean cancelOneExpired(Order order) {
        // 条件关闭：只有仍为待确认的单才会被关掉，重复执行天然幂等。
        int rows = orderMapper.close(order.getId(), OrderStatus.CANCELLED,
                TIMEOUT_CANCEL_STATUSES, TIMEOUT_CANCEL_REASON);
        if (rows != 1) {
            return false;
        }
        releaseItems(order);
        cancelPendingAppointment(order.getId());
        return true;
    }

    /**
     * 完成流转后把占用的物品置为已下架，避免物品停留在已锁定状态。
     */
    private void closeItems(Order order) {
        closeItem(order.getMyItemId());
        closeItem(order.getTargetItemId());
    }

    /**
     * 关闭单件物品：仅当仍为已锁定时置为已下架，状态不符说明数据已变化。
     */
    private void closeItem(Integer itemId) {
        if (itemId == null) {
            return;
        }
        if (itemMapper.updateStatus(itemId, ItemStatus.LOCKED, ItemStatus.OFF_SHELF) != 1) {
            throw new BusinessException(ResultCode.ITEM_STATUS_INVALID, "物品状态异常，无法完成流转");
        }
    }

    @Override
    public PageResult<OrderVO> listMine(HttpSession session, Integer status, PageQuery query) {
        Integer userId = requireUserId(session);
        if (status != null && !OrderStatus.isValid(status)) {
            throw param("状态只能取 0-5");
        }
        PageQuery safeQuery = new PageQuery(
                query == null ? PageQuery.DEFAULT_PAGE_NUM : query.getPageNum(), MY_PAGE_SIZE);
        long total = orderMapper.countMine(userId, status);
        if (total == 0) {
            return new PageResult<>(0, safeQuery.getPageNum(), MY_PAGE_SIZE, new ArrayList<>());
        }
        List<Order> orders = orderMapper.selectMine(
                userId, status, safeQuery.getOffset(), MY_PAGE_SIZE);
        if (orders == null || orders.isEmpty()) {
            return new PageResult<>(total, safeQuery.getPageNum(), MY_PAGE_SIZE, new ArrayList<>());
        }
        Map<Integer, Item> itemMap = loadItems(orders);
        List<OrderVO> list = new ArrayList<>(orders.size());
        for (Order order : orders) {
            list.add(toVO(order,
                    itemMap.get(order.getTargetItemId()),
                    itemMap.get(order.getMyItemId()),
                    userId));
        }
        return new PageResult<>(total, safeQuery.getPageNum(), MY_PAGE_SIZE, list);
    }

    /**
     * 锁定物品：仅当状态为在售且未删除时置为已锁定。
     */
    private void lockItem(Integer itemId) {
        if (itemMapper.updateStatus(itemId, ItemStatus.ON_SALE, ItemStatus.LOCKED) != 1) {
            throw new BusinessException(ResultCode.ORDER_ITEM_LOCKED);
        }
    }

    /**
     * 解锁物品：仅当状态为已锁定时恢复在售。
     */
    private void unlockItem(Integer itemId) {
        if (itemId != null
                && itemMapper.updateStatus(itemId, ItemStatus.LOCKED, ItemStatus.ON_SALE) != 1) {
            throw new BusinessException(ResultCode.ITEM_STATUS_INVALID, "物品状态异常，无法解锁");
        }
    }

    /**
     * 成对释放流转单占用的物品：交换释放两件，寄售只释放目标物品。
     */
    private void releaseItems(Order order) {
        if (order.getMyItemId() != null) {
            unlockItem(order.getMyItemId());
        }
        if (order.getTargetItemId() != null) {
            unlockItem(order.getTargetItemId());
        }
    }

    /**
     * 流转单关闭时同步取消仍在待核销的预约并释放时段名额，避免名额与预约悬挂。
     */
    private void cancelPendingAppointment(Integer orderId) {
        Appointment appointment = appointmentMapper.selectByOrderId(orderId);
        if (appointment == null
                || !Integer.valueOf(AppointmentStatus.PENDING).equals(appointment.getStatus())) {
            return;
        }
        if (appointmentMapper.updateStatus(appointment.getId(),
                AppointmentStatus.PENDING, AppointmentStatus.CANCELLED) != 1) {
            throw statusInvalid("预约状态已变化，请刷新后重试");
        }
        appointmentSlotMapper.releaseSlot(appointment.getSlotStart(), appointment.getPlace());
    }

    /**
     * 生成单号并插入流转单，唯一索引冲突时重试；单号统一由 OrderNoGenerator 生成。
     */
    private void insertOrder(Order order, boolean exchange) {
        for (int attempt = 0; attempt < ORDER_NO_RETRY; attempt++) {
            order.setOrderNo(exchange ? orderNoGenerator.nextExchange()
                    : orderNoGenerator.nextConsign());
            try {
                if (orderMapper.insert(order) == 1 && order.getId() != null) {
                    return;
                }
            } catch (DuplicateKeyException exception) {
                order.setId(null);
            }
        }
        throw new BusinessException(ResultCode.SYSTEM_ERROR, "流转单号生成失败，请重试");
    }

    private Item requireVisibleItem(Integer itemId) {
        if (itemId == null) {
            throw new BusinessException(ResultCode.ITEM_NOT_FOUND);
        }
        Item item = itemMapper.selectById(itemId);
        if (item == null
                || Integer.valueOf(1).equals(item.getIsDeleted())
                || Integer.valueOf(ItemStatus.DELETED).equals(item.getStatus())) {
            throw new BusinessException(ResultCode.ITEM_NOT_FOUND);
        }
        return item;
    }

    private void requireOnSale(Item item) {
        if (Integer.valueOf(ItemStatus.LOCKED).equals(item.getStatus())) {
            throw new BusinessException(ResultCode.ORDER_ITEM_LOCKED);
        }
        if (!Integer.valueOf(ItemStatus.ON_SALE).equals(item.getStatus())) {
            throw new BusinessException(ResultCode.ITEM_STATUS_INVALID, "物品不在售");
        }
    }

    private Order requireOrder(Integer orderId) {
        if (orderId == null) {
            throw new BusinessException(ResultCode.ORDER_NOT_FOUND);
        }
        Order order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new BusinessException(ResultCode.ORDER_NOT_FOUND);
        }
        return order;
    }

    private void requireParticipant(Integer userId, Order order) {
        if (!userId.equals(order.getInitiatorId()) && !userId.equals(order.getReceiverId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "只能操作自己参与的流转单");
        }
    }

    private String normalizeEndReason(String reason) {
        return normalizeEndReason(reason, DEFAULT_CANCEL_REASON);
    }

    private String normalizeEndReason(String reason, String defaultReason) {
        String value = reason == null ? "" : reason.trim();
        if (value.isEmpty()) {
            return defaultReason;
        }
        if (value.length() > END_REASON_MAX_LENGTH) {
            throw param("结束原因不能超过 255 个字");
        }
        return value;
    }

    private Map<Integer, Item> loadItems(List<Order> orders) {
        Set<Integer> ids = new LinkedHashSet<>();
        for (Order order : orders) {
            if (order.getTargetItemId() != null) {
                ids.add(order.getTargetItemId());
            }
            if (order.getMyItemId() != null) {
                ids.add(order.getMyItemId());
            }
        }
        Map<Integer, Item> itemMap = new HashMap<>();
        if (ids.isEmpty()) {
            return itemMap;
        }
        List<Item> items = itemMapper.selectByIds(new ArrayList<>(ids));
        if (items == null) {
            return itemMap;
        }
        for (Item item : items) {
            itemMap.put(item.getId(), item);
        }
        return itemMap;
    }

    private OrderVO toVO(Order order, Item targetItem, Item myItem, Integer userId) {
        OrderVO vo = new OrderVO();
        vo.setId(order.getId());
        vo.setOrderNo(order.getOrderNo());
        vo.setMode(order.getMode());
        vo.setInitiatorId(order.getInitiatorId());
        vo.setReceiverId(order.getReceiverId());
        vo.setMyItemId(order.getMyItemId());
        vo.setTargetItemId(order.getTargetItemId());
        vo.setOrderStatus(order.getOrderStatus());
        vo.setOrderStatusText(OrderStatus.text(order.getOrderStatus()));
        vo.setEndReason(order.getEndReason());
        vo.setFinishTime(formatTime(order.getFinishTime()));
        vo.setCreatedAt(formatTime(order.getCreatedAt()));
        boolean initiator = userId.equals(order.getInitiatorId());
        vo.setRole(initiator ? "initiator" : "receiver");
        vo.setCounterpartId(initiator ? order.getReceiverId() : order.getInitiatorId());
        vo.setTargetItemTitle(targetItem == null ? null : targetItem.getTitle());
        vo.setMyItemTitle(myItem == null ? null : myItem.getTitle());
        return vo;
    }

    private String formatTime(LocalDateTime time) {
        return time == null ? null : time.format(TIME_FORMAT);
    }

    private Integer requireUserId(HttpSession session) {
        Object userId = session == null ? null : session.getAttribute(SessionKeys.USER_ID);
        if (!(userId instanceof Integer)) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        return (Integer) userId;
    }

    private BusinessException statusInvalid() {
        return new BusinessException(ResultCode.ORDER_STATUS_INVALID);
    }

    private BusinessException statusInvalid(String message) {
        return new BusinessException(ResultCode.ORDER_STATUS_INVALID, message);
    }

    private BusinessException param(String message) {
        return new BusinessException(ResultCode.PARAM_ERROR, message);
    }
}
