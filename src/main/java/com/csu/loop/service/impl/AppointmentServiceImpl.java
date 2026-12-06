package com.csu.loop.service.impl;

import com.csu.loop.common.AppointmentStatus;
import com.csu.loop.common.BusinessException;
import com.csu.loop.common.OrderStatus;
import com.csu.loop.common.PageQuery;
import com.csu.loop.common.PageResult;
import com.csu.loop.common.ResultCode;
import com.csu.loop.common.SessionKeys;
import com.csu.loop.dto.AppointmentCreateRequest;
import com.csu.loop.dto.AppointmentVerifyRequest;
import com.csu.loop.mapper.AppointmentMapper;
import com.csu.loop.mapper.AppointmentSlotMapper;
import com.csu.loop.mapper.OrderMapper;
import com.csu.loop.po.Appointment;
import com.csu.loop.po.Order;
import com.csu.loop.service.AppointmentExpiryService;
import com.csu.loop.service.AppointmentService;
import com.csu.loop.service.AppointmentSlotService;
import com.csu.loop.service.CreditService;
import com.csu.loop.service.NotificationService;
import com.csu.loop.service.OrderService;
import com.csu.loop.vo.AppointmentVO;
import jakarta.servlet.http.HttpSession;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 面交预约服务实现。
 *
 * <p>名额通过 t_appointment_slot 的条件更新原子占用；核销与取消使用
 * {@code status = 0} 的条件更新，保证同一预约只会被成功处理一次。</p>
 */
@Service
public class AppointmentServiceImpl implements AppointmentService {

    private static final int MY_PAGE_SIZE = 12;
    private static final int SLOT_CAPACITY = 10;
    private static final int VERIFY_GRACE_HOURS = 24;
    private static final int PLACE_MAX_LENGTH = 50;
    private static final int VERIFY_CODE_RETRY = 10;
    private static final int VERIFY_CODE_MIN = 10000000;
    private static final int VERIFY_CODE_RANGE = 90000000;
    private static final int CREDIT_FINISH_VALUE = 5;
    private static final String RULE_FINISH = "FINISH";
    private static final String TEMPLATE_ORDER_DONE = "ORDER_DONE";
    private static final String REASON_CANCEL = "预约已取消";
    private static final String MESSAGE_FINISH = "完成流转 +5 分";

    private static final DateTimeFormatter DATE_TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final DateTimeFormatter[] PARSE_FORMATS = new DateTimeFormatter[] {
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
            DateTimeFormatter.ISO_LOCAL_DATE_TIME
    };
    private static final SecureRandom RANDOM = new SecureRandom();

    private final AppointmentMapper appointmentMapper;
    private final AppointmentSlotMapper appointmentSlotMapper;
    private final OrderMapper orderMapper;
    private final OrderService orderService;
    private final CreditService creditService;
    private final NotificationService notificationService;
    private final AppointmentExpiryService appointmentExpiryService;
    private final AppointmentSlotService appointmentSlotService;

    public AppointmentServiceImpl(AppointmentMapper appointmentMapper,
                                  AppointmentSlotMapper appointmentSlotMapper,
                                  OrderMapper orderMapper,
                                  OrderService orderService,
                                  CreditService creditService,
                                  NotificationService notificationService,
                                  AppointmentSlotService appointmentSlotService,
                                  AppointmentExpiryService appointmentExpiryService) {
        this.appointmentMapper = appointmentMapper;
        this.appointmentSlotMapper = appointmentSlotMapper;
        this.orderMapper = orderMapper;
        this.orderService = orderService;
        this.creditService = creditService;
        this.notificationService = notificationService;
        this.appointmentExpiryService = appointmentExpiryService;
        this.appointmentSlotService = appointmentSlotService;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AppointmentVO create(HttpSession session, AppointmentCreateRequest request) {
        Integer userId = requireUserId(session);
        if (request == null) {
            throw param("请求体不能为空");
        }
        Integer orderId = request.getOrderId();
        if (orderId == null) {
            throw param("流转单id不能为空");
        }
        Order order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new BusinessException(ResultCode.ORDER_NOT_FOUND);
        }
        requireParticipant(userId, order);
        if (!Integer.valueOf(OrderStatus.CONFIRMED).equals(order.getOrderStatus())) {
            throw new BusinessException(ResultCode.ORDER_STATUS_INVALID, "只有已确认的流转单可以创建预约");
        }
        if (appointmentMapper.selectByOrderId(orderId) != null) {
            throw new BusinessException(ResultCode.ORDER_STATUS_INVALID, "该流转单已有预约");
        }

        LocalDateTime slotStart = truncateToMinute(parseDateTime(request.getSlotStart(), "预约开始时间"));
        LocalDateTime slotEnd = truncateToMinute(parseDateTime(request.getSlotEnd(), "预约结束时间"));
        if (!slotEnd.isAfter(slotStart)) {
            throw param("预约结束时间必须晚于开始时间");
        }
        if (!slotStart.isAfter(LocalDateTime.now())) {
            throw param("预约开始时间必须晚于当前时间");
        }
        String place = normalizePlace(request.getPlace());

        appointmentSlotService.ensureSlot(slotStart, place);
        if (appointmentSlotMapper.tryBookSlot(slotStart, place, SLOT_CAPACITY) != 1) {
            throw new BusinessException(ResultCode.APPOINTMENT_FULL);
        }
        if (orderMapper.updateStatus(orderId, OrderStatus.CONFIRMED, OrderStatus.MEETING) != 1) {
            throw new BusinessException(ResultCode.ORDER_STATUS_INVALID, "流转单状态已变化，请刷新后重试");
        }

        Appointment appointment = new Appointment();
        appointment.setOrderId(orderId);
        appointment.setSlotStart(slotStart);
        appointment.setSlotEnd(slotEnd);
        appointment.setPlace(place);
        appointment.setStatus(AppointmentStatus.PENDING);
        insertAppointment(appointment);
        LocalDateTime now = LocalDateTime.now();
        appointment.setCreatedAt(now);
        appointment.setUpdatedAt(now);
        return toVO(appointment, order);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AppointmentVO verify(HttpSession session, AppointmentVerifyRequest request) {
        Integer userId = requireUserId(session);
        if (request == null) {
            throw param("请求体不能为空");
        }
        String verifyCode = trimToNull(request.getVerifyCode());
        if (verifyCode == null) {
            throw param("核销码不能为空");
        }
        Appointment appointment = appointmentMapper.selectByVerifyCode(verifyCode);
        if (appointment == null) {
            throw verifyInvalid();
        }
        if (!Integer.valueOf(AppointmentStatus.PENDING).equals(appointment.getStatus())) {
            throw verifyInvalid("核销码已使用或已失效");
        }

        Order order = orderMapper.selectById(appointment.getOrderId());
        if (order == null) {
            throw new BusinessException(ResultCode.ORDER_NOT_FOUND);
        }
        requireParticipant(userId, order);
        String requestOrderNo = trimToNull(request.getOrderNo());
        if (requestOrderNo != null && !requestOrderNo.equals(order.getOrderNo())) {
            throw verifyInvalid("核销码与流转单号不一致");
        }
        if (request.getOrderId() != null && !request.getOrderId().equals(order.getId())) {
            throw verifyInvalid("核销码与流转单号不一致");
        }
        if (isExpired(appointment, LocalDateTime.now())) {
            appointmentExpiryService.sweepExpired();
            throw verifyInvalid("核销码已过期");
        }
        if (!Integer.valueOf(OrderStatus.MEETING).equals(order.getOrderStatus())) {
            throw new BusinessException(ResultCode.ORDER_STATUS_INVALID, "流转单当前状态不可核销");
        }

        if (appointmentMapper.updateStatus(
                appointment.getId(), AppointmentStatus.PENDING, AppointmentStatus.VERIFIED) != 1) {
            throw verifyInvalid("核销码已使用或已失效");
        }
        orderService.complete(order.getId());
        creditService.change(order.getInitiatorId(), CREDIT_FINISH_VALUE,
                RULE_FINISH, order.getOrderNo(), MESSAGE_FINISH);
        creditService.change(order.getReceiverId(), CREDIT_FINISH_VALUE,
                RULE_FINISH, order.getOrderNo(), MESSAGE_FINISH);

        Map<String, String> variables = messageVariables(order.getOrderNo());
        notificationService.send(order.getInitiatorId(), TEMPLATE_ORDER_DONE, order.getOrderNo(), variables);
        notificationService.send(order.getReceiverId(), TEMPLATE_ORDER_DONE, order.getOrderNo(), variables);

        appointment.setStatus(AppointmentStatus.VERIFIED);
        appointment.setUpdatedAt(LocalDateTime.now());
        return toVO(appointment, order);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(HttpSession session, Integer appointmentId) {
        Integer userId = requireUserId(session);
        if (appointmentId == null) {
            throw param("预约id不能为空");
        }
        Appointment appointment = appointmentMapper.selectById(appointmentId);
        if (appointment == null) {
            throw new BusinessException(ResultCode.APPOINTMENT_NOT_FOUND);
        }
        Order order = orderMapper.selectById(appointment.getOrderId());
        if (order == null) {
            throw new BusinessException(ResultCode.ORDER_NOT_FOUND);
        }
        requireParticipant(userId, order);
        if (!Integer.valueOf(AppointmentStatus.PENDING).equals(appointment.getStatus())) {
            throw new BusinessException(ResultCode.ORDER_STATUS_INVALID, "预约已核销或已取消");
        }
        if (LocalDateTime.now().isAfter(appointment.getSlotStart().minusHours(1))) {
            throw new BusinessException(ResultCode.APPOINTMENT_CANCEL_EXPIRED);
        }
        if (appointmentMapper.updateStatus(
                appointment.getId(), AppointmentStatus.PENDING, AppointmentStatus.CANCELLED) != 1) {
            throw new BusinessException(ResultCode.ORDER_STATUS_INVALID, "预约状态已变化，请刷新后重试");
        }
        appointmentSlotMapper.releaseSlot(appointment.getSlotStart(), appointment.getPlace());
        if (OrderStatus.isAllowed(order.getOrderStatus(), OrderStatus.CANCELLED)) {
            orderService.cancel(session, order.getId(), REASON_CANCEL);
        }
    }

    @Override
    public PageResult<AppointmentVO> listMine(HttpSession session, Integer status, PageQuery query) {
        Integer userId = requireUserId(session);
        if (status != null && !AppointmentStatus.isValid(status)) {
            throw param("状态只能取 0-2");
        }
        appointmentExpiryService.sweepExpired();
        PageQuery safeQuery = new PageQuery(
                query == null ? PageQuery.DEFAULT_PAGE_NUM : query.getPageNum(), MY_PAGE_SIZE);
        long total = appointmentMapper.countMine(userId, status);
        if (total == 0) {
            return new PageResult<>(0, safeQuery.getPageNum(), MY_PAGE_SIZE, new ArrayList<>());
        }
        List<Appointment> appointments = appointmentMapper.selectMine(
                userId, status, safeQuery.getOffset(), MY_PAGE_SIZE);
        if (appointments == null || appointments.isEmpty()) {
            return new PageResult<>(total, safeQuery.getPageNum(), MY_PAGE_SIZE, new ArrayList<>());
        }
        List<Integer> orderIds = new ArrayList<>(appointments.size());
        for (Appointment appointment : appointments) {
            orderIds.add(appointment.getOrderId());
        }
        List<Order> orders = orderMapper.selectByIds(orderIds);
        Map<Integer, Order> orderMap = new HashMap<>();
        if (orders != null) {
            for (Order order : orders) {
                orderMap.put(order.getId(), order);
            }
        }
        List<AppointmentVO> list = new ArrayList<>(appointments.size());
        for (Appointment appointment : appointments) {
            list.add(toVO(appointment, orderMap.get(appointment.getOrderId())));
        }
        return new PageResult<>(total, safeQuery.getPageNum(), MY_PAGE_SIZE, list);
    }

    /**
     * 生成核销码并插入预约，唯一索引冲突时重试。
     */
    private void insertAppointment(Appointment appointment) {
        for (int attempt = 0; attempt < VERIFY_CODE_RETRY; attempt++) {
            appointment.setId(null);
            appointment.setVerifyCode(nextVerifyCode());
            try {
                if (appointmentMapper.insert(appointment) == 1 && appointment.getId() != null) {
                    return;
                }
            } catch (DuplicateKeyException exception) {
                String message = exception.getMessage() == null ? "" : exception.getMessage();
                if (message.contains("uk_order_id")) {
                    throw new BusinessException(ResultCode.ORDER_STATUS_INVALID, "该流转单已有预约");
                }
                if (!message.contains("uk_verify_code")) {
                    throw exception;
                }
                appointment.setId(null);
            }
        }
        throw new BusinessException(ResultCode.SYSTEM_ERROR, "核销码生成失败，请重试");
    }

    /**
     * 8 位数字核销码，首位非 0，避免被调用方按数字解析时丢失前导零。
     */
    private String nextVerifyCode() {
        for (int attempt = 0; attempt < VERIFY_CODE_RETRY; attempt++) {
            String code = String.valueOf(VERIFY_CODE_MIN + RANDOM.nextInt(VERIFY_CODE_RANGE));
            if (appointmentMapper.selectByVerifyCode(code) == null) {
                return code;
            }
        }
        throw new BusinessException(ResultCode.SYSTEM_ERROR, "核销码生成失败，请重试");
    }

    private boolean isExpired(Appointment appointment, LocalDateTime now) {
        return appointment.getSlotEnd() != null
                && now.isAfter(appointment.getSlotEnd().plusHours(VERIFY_GRACE_HOURS));
    }

    private LocalDateTime parseDateTime(String value, String fieldName) {
        String text = trimToNull(value);
        if (text == null) {
            throw param(fieldName + "不能为空");
        }
        for (DateTimeFormatter formatter : PARSE_FORMATS) {
            try {
                return LocalDateTime.parse(text, formatter);
            } catch (DateTimeParseException ignored) {
                // 继续尝试下一种格式
            }
        }
        throw param(fieldName + "格式不正确，应为 yyyy-MM-dd HH:mm");
    }

    /**
     * 统一截断到分钟，避免同一时段因秒数不同被拆成多个名额桶。
     */
    private LocalDateTime truncateToMinute(LocalDateTime time) {
        return time.withSecond(0).withNano(0);
    }

    private String normalizePlace(String place) {
        String text = trimToNull(place);
        if (text == null) {
            throw param("面交地点不能为空");
        }
        if (text.length() > PLACE_MAX_LENGTH) {
            throw param("面交地点不能超过 50 个字符");
        }
        return text;
    }

    private Map<String, String> messageVariables(String orderNo) {
        Map<String, String> variables = new LinkedHashMap<>();
        variables.put("orderNo", orderNo);
        return variables;
    }

    private AppointmentVO toVO(Appointment appointment, Order order) {
        AppointmentVO vo = new AppointmentVO();
        vo.setId(appointment.getId());
        vo.setOrderId(appointment.getOrderId());
        vo.setOrderNo(order == null ? null : order.getOrderNo());
        vo.setSlotStart(format(appointment.getSlotStart()));
        vo.setSlotEnd(format(appointment.getSlotEnd()));
        vo.setPlace(appointment.getPlace());
        vo.setVerifyCode(appointment.getVerifyCode());
        vo.setStatus(appointment.getStatus());
        vo.setStatusText(AppointmentStatus.text(appointment.getStatus()));
        vo.setCreatedAt(format(appointment.getCreatedAt()));
        vo.setUpdatedAt(format(appointment.getUpdatedAt()));
        return vo;
    }

    private String format(LocalDateTime time) {
        return time == null ? null : time.format(DATE_TIME_FORMAT);
    }

    private Integer requireUserId(HttpSession session) {
        Object userId = session == null ? null : session.getAttribute(SessionKeys.USER_ID);
        if (userId instanceof Integer) {
            return (Integer) userId;
        }
        throw new BusinessException(ResultCode.UNAUTHORIZED);
    }

    private void requireParticipant(Integer userId, Order order) {
        if (!userId.equals(order.getInitiatorId()) && !userId.equals(order.getReceiverId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "只有流转双方可以操作预约");
        }
    }

    private BusinessException verifyInvalid() {
        return new BusinessException(ResultCode.VERIFY_CODE_INVALID);
    }

    private BusinessException verifyInvalid(String message) {
        return new BusinessException(ResultCode.VERIFY_CODE_INVALID, message);
    }

    private BusinessException param(String message) {
        return new BusinessException(ResultCode.PARAM_ERROR, message);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}