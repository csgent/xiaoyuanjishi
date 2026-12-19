package com.csu.loop.service.impl;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.OrderStatus;
import com.csu.loop.common.ResultCode;
import com.csu.loop.common.SessionKeys;
import com.csu.loop.common.util.CreditRuleEngine;
import com.csu.loop.dto.ReviewRequest;
import com.csu.loop.mapper.OrderMapper;
import com.csu.loop.mapper.ReviewMapper;
import com.csu.loop.mapper.UserMapper;
import com.csu.loop.po.Order;
import com.csu.loop.po.Review;
import com.csu.loop.service.CreditService;
import com.csu.loop.service.ReviewService;
import com.csu.loop.vo.ReviewVO;
import jakarta.servlet.http.HttpSession;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 评价与评价奖励实现。评价、计分判断和加分在同一事务内完成。
 */
@Service
public class ReviewServiceImpl implements ReviewService {

    private static final String GOOD_REVIEW = "GOOD_REVIEW";
    private static final int DEFAULT_SCORE = 5;
    private static final int ANTI_ABUSE_DAYS = 7;
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final OrderMapper orderMapper;
    private final ReviewMapper reviewMapper;
    private final UserMapper userMapper;
    private final CreditRuleEngine creditRuleEngine;
    private final CreditService creditService;

    public ReviewServiceImpl(OrderMapper orderMapper,
                             ReviewMapper reviewMapper,
                             UserMapper userMapper,
                             CreditRuleEngine creditRuleEngine,
                             CreditService creditService) {
        this.orderMapper = orderMapper;
        this.reviewMapper = reviewMapper;
        this.userMapper = userMapper;
        this.creditRuleEngine = creditRuleEngine;
        this.creditService = creditService;
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public ReviewVO submit(HttpSession session, ReviewRequest request) {
        Integer fromUserId = requireUserId(session);
        if (request == null || request.getOrderId() == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "流转单不能为空");
        }
        Order order = orderMapper.selectById(request.getOrderId());
        if (order == null) {
            throw new BusinessException(ResultCode.ORDER_NOT_FOUND);
        }

        Integer toUserId = resolveReviewTarget(order, fromUserId);
        if (order.getOrderStatus() == null || order.getOrderStatus() != OrderStatus.COMPLETED) {
            throw new BusinessException(ResultCode.ORDER_STATUS_INVALID, "流转单完成后才能评价");
        }

        // 按 id 升序锁定同一对用户；读已提交确保拿到锁后重新读取已提交的评价，避免旧快照绕过 7 天防刷。
        List<Integer> locked = userMapper.lockUserPair(fromUserId, toUserId);
        int expectedUsers = fromUserId.equals(toUserId) ? 1 : 2;
        if (locked == null || locked.size() < expectedUsers) {
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "评价用户不存在");
        }

        if (reviewMapper.selectByOrderAndFrom(order.getId(), fromUserId) != null) {
            throw new BusinessException(ResultCode.REVIEW_DUPLICATE);
        }

        LocalDateTime now = LocalDateTime.now();
        int recentReviews = reviewMapper.countRecentPairReviews(
                fromUserId, toUserId, now.minusDays(ANTI_ABUSE_DAYS));
        boolean creditAwarded = recentReviews == 0;

        Review review = new Review();
        review.setOrderId(order.getId());
        review.setFromUserId(fromUserId);
        review.setToUserId(toUserId);
        review.setScore(request.getScore() == null ? DEFAULT_SCORE : request.getScore());
        review.setContent(normalize(request.getContent(), 500));
        review.setTags(normalize(request.getTags(), 255));
        review.setIsAnonymous(request.getIsAnonymous() == null ? 0 : request.getIsAnonymous());
        try {
            reviewMapper.insert(review);
        } catch (DuplicateKeyException e) {
            // uk_order_from 是并发重复评价的最终兜底。
            throw new BusinessException(ResultCode.REVIEW_DUPLICATE);
        }

        int creditDelta = 0;
        if (creditAwarded) {
            creditDelta = creditRuleEngine.delta(GOOD_REVIEW);
            String bizNo = "REVIEW_" + (order.getOrderNo() == null
                    ? "ORDER_" + order.getId() : order.getOrderNo().trim());
            creditService.change(toUserId, creditDelta, GOOD_REVIEW, bizNo, "完成流转单评价奖励");
        }

        ReviewVO vo = new ReviewVO();
        vo.setId(review.getId());
        vo.setOrderId(review.getOrderId());
        vo.setFromUserId(review.getFromUserId());
        vo.setToUserId(review.getToUserId());
        vo.setScore(review.getScore());
        vo.setContent(review.getContent());
        vo.setTags(review.getTags());
        vo.setIsAnonymous(review.getIsAnonymous());
        vo.setCreditAwarded(creditAwarded);
        vo.setCreditDelta(creditDelta);
        vo.setCreatedAt(TIME_FORMATTER.format(now));
        return vo;
    }

    private Integer resolveReviewTarget(Order order, Integer userId) {
        Integer initiatorId = order.getInitiatorId();
        Integer receiverId = order.getReceiverId();
        Integer target;
        if (userId.equals(initiatorId)) {
            target = receiverId;
        } else if (userId.equals(receiverId)) {
            target = initiatorId;
        } else {
            throw new BusinessException(ResultCode.FORBIDDEN, "只有流转单当事人可以评价");
        }
        if (target == null || target.equals(userId)) {
            throw new BusinessException(ResultCode.ORDER_STATUS_INVALID, "流转单评价对象无效");
        }
        return target;
    }

    private Integer requireUserId(HttpSession session) {
        Object value = session == null ? null : session.getAttribute(SessionKeys.USER_ID);
        if (value == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        return (Integer) value;
    }

    private String normalize(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        return trimmed.length() <= maxLength ? trimmed : trimmed.substring(0, maxLength);
    }
}
