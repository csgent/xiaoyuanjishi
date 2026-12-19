package com.csu.loop.service.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.OrderStatus;
import com.csu.loop.common.SessionKeys;
import com.csu.loop.mapper.OrderMapper;
import com.csu.loop.po.Order;
import com.csu.loop.service.NotificationService;
import jakarta.servlet.http.HttpSession;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.Test;

/**
 * 流转单确认后的消息通知：通知接收方（发起人）在状态更新成功之后发送。
 */
public class OrderServiceImplTest {

    @Test
    public void confirmUpdatesStatusThenNotifiesInitiatorWithOrderConfirmedTemplate() {
        Order order = pendingOrder(11, 100, 200, "EX202612190001");
        List<String> events = new ArrayList<>();
        OrderMapper orderMapper = orderMapper(order, events);
        CapturingNotificationService notification = new CapturingNotificationService(events);
        OrderServiceImpl service = new OrderServiceImpl(orderMapper, null, null, null, null, notification, null);

        service.confirm(session(200), 11);

        assertEquals(Integer.valueOf(OrderStatus.CONFIRMED), order.getOrderStatus());
        assertEquals(java.util.Arrays.asList("update", "send"), events);
        assertEquals(Integer.valueOf(100), notification.userId);
        assertEquals("ORDER_CONFIRMED", notification.templateCode);
        assertEquals("EX202612190001", notification.bizNo);
        assertEquals("EX202612190001", notification.variables.get("orderNo"));
    }

    @Test
    public void confirmStillSucceedsAndKeepsConfirmedStatusWhenNotificationWriteFails() {
        Order order = pendingOrder(12, 100, 200, "EX202612190002");
        List<String> events = new ArrayList<>();
        OrderMapper orderMapper = orderMapper(order, events);
        NotificationService failing = (userId, templateCode, bizNo, variables) -> {
            events.add("send");
            throw new IllegalStateException("message insert failed");
        };
        OrderServiceImpl service = new OrderServiceImpl(orderMapper, null, null, null, null, failing, null);

        service.confirm(session(200), 12);

        assertEquals(Integer.valueOf(OrderStatus.CONFIRMED), order.getOrderStatus());
        assertEquals(java.util.Arrays.asList("update", "send"), events);
    }

    @Test
    public void confirmDoesNotNotifyWhenReceiverIsWrongOrStatusUpdateLosesRace() {
        Order order = pendingOrder(13, 100, 200, "EX202612190003");
        List<String> events = new ArrayList<>();
        OrderMapper orderMapper = orderMapper(order, events);
        CapturingNotificationService notification = new CapturingNotificationService(events);
        OrderServiceImpl service = new OrderServiceImpl(orderMapper, null, null, null, null, notification, null);

        try {
            service.confirm(session(100), 13);
            fail("initiator must not confirm the order");
        } catch (BusinessException expected) {
            assertEquals("只有接收方可以确认流转单", expected.getMessage());
        }
        assertEquals(Integer.valueOf(OrderStatus.PENDING), order.getOrderStatus());
        assertEquals(0, notification.calls);

        Order racingOrder = pendingOrder(14, 101, 201, "EX202612190004");
        List<String> raceEvents = new ArrayList<>();
        OrderMapper racingMapper = racingOrderMapperUpdateReturnsZero(racingOrder, raceEvents);
        CapturingNotificationService raceNotification = new CapturingNotificationService(raceEvents);
        OrderServiceImpl raceService = new OrderServiceImpl(racingMapper, null, null, null, null, raceNotification, null);
        try {
            raceService.confirm(session(201), 14);
            fail("state race must fail confirmation");
        } catch (BusinessException expected) {
            assertEquals(com.csu.loop.common.ResultCode.ORDER_STATUS_INVALID.getCode(), expected.getCode());
        }
        assertEquals(0, raceNotification.calls);
    }

    private static Order pendingOrder(int id, int initiatorId, int receiverId, String orderNo) {
        Order order = new Order();
        order.setId(id);
        order.setOrderNo(orderNo);
        order.setInitiatorId(initiatorId);
        order.setReceiverId(receiverId);
        order.setOrderStatus(OrderStatus.PENDING);
        return order;
    }

    private static OrderMapper orderMapper(Order order, List<String> events) {
        return (OrderMapper) Proxy.newProxyInstance(
                OrderMapper.class.getClassLoader(),
                new Class<?>[]{OrderMapper.class},
                (proxy, method, args) -> {
                    if ("selectById".equals(method.getName())) {
                        return order;
                    }
                    if ("updateStatus".equals(method.getName())) {
                        events.add("update");
                        order.setOrderStatus((Integer) args[2]);
                        return 1;
                    }
                    return null;
                });
    }

    private static OrderMapper racingOrderMapperUpdateReturnsZero(Order order, List<String> events) {
        return (OrderMapper) Proxy.newProxyInstance(
                OrderMapper.class.getClassLoader(),
                new Class<?>[]{OrderMapper.class},
                (proxy, method, args) -> {
                    if ("selectById".equals(method.getName())) {
                        return order;
                    }
                    if ("updateStatus".equals(method.getName())) {
                        events.add("update");
                        return 0;
                    }
                    return null;
                });
    }

    private static HttpSession session(Integer userId) {
        return (HttpSession) Proxy.newProxyInstance(
                HttpSession.class.getClassLoader(),
                new Class<?>[]{HttpSession.class},
                (proxy, method, args) -> {
                    if ("getAttribute".equals(method.getName())) {
                        return SessionKeys.USER_ID.equals(args[0]) ? userId : null;
                    }
                    if ("toString".equals(method.getName())) {
                        return "FakeHttpSession";
                    }
                    return null;
                });
    }

    private static final class CapturingNotificationService implements NotificationService {

        private final List<String> events;
        private Integer userId;
        private String templateCode;
        private String bizNo;
        private Map<String, String> variables;
        private int calls;

        private CapturingNotificationService(List<String> events) {
            this.events = events;
        }

        @Override
        public void send(Integer userId, String templateCode, String bizNo, Map<String, String> variables) {
            this.calls++;
            this.events.add("send");
            this.userId = userId;
            this.templateCode = templateCode;
            this.bizNo = bizNo;
            this.variables = variables;
        }
    }
}
