package com.csu.loop.service.impl;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.CreditLevel;
import com.csu.loop.common.PageQuery;
import com.csu.loop.common.PageResult;
import com.csu.loop.common.ResultCode;
import com.csu.loop.common.SessionKeys;
import com.csu.loop.mapper.CreditLogMapper;
import com.csu.loop.mapper.UserMapper;
import com.csu.loop.po.CreditLog;
import com.csu.loop.po.User;
import com.csu.loop.service.CreditQueryService;
import com.csu.loop.vo.CreditLogVO;
import com.csu.loop.vo.CreditSummaryVO;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * 积分摘要与流水的查询实现。等级、发布权限只读实时信用分，不保存冗余标记。
 */
@Service
public class CreditQueryServiceImpl implements CreditQueryService {

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final UserMapper userMapper;
    private final CreditLogMapper creditLogMapper;

    public CreditQueryServiceImpl(UserMapper userMapper, CreditLogMapper creditLogMapper) {
        this.userMapper = userMapper;
        this.creditLogMapper = creditLogMapper;
    }

    @Override
    @Transactional(rollbackFor = Exception.class, readOnly = true)
    public CreditSummaryVO summary(HttpSession session) {
        Integer userId = requireUserId(session);
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户不存在或未登录");
        }
        int score = user.getCreditScore() == null ? 0 : user.getCreditScore();
        CreditSummaryVO vo = new CreditSummaryVO();
        vo.setUserId(userId);
        vo.setCreditScore(score);
        vo.setLevel(CreditLevel.fromScore(score).getLabel());
        vo.setCanPublish(CreditLevel.canPublish(score));
        vo.setPublishAllowed(CreditLevel.canPublish(score));
        vo.setPublishThreshold(CreditLevel.PUBLISH_MIN_SCORE);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class, readOnly = true)
    public PageResult<CreditLogVO> logs(HttpSession session, PageQuery query) {
        Integer userId = requireUserId(session);
        PageQuery pageQuery = query == null ? new PageQuery() : query;
        long total = creditLogMapper.countByUserId(userId);
        List<CreditLog> rows = creditLogMapper.selectPageByUserId(
                userId, pageQuery.getOffset(), pageQuery.getPageSize());
        List<CreditLogVO> list = new ArrayList<>(rows.size());
        for (CreditLog row : rows) {
            CreditLogVO vo = new CreditLogVO();
            vo.setId(row.getId());
            vo.setChangeValue(row.getChangeValue());
            vo.setAfterValue(row.getAfterValue());
            vo.setRuleCode(row.getRuleCode());
            vo.setBizNo(row.getBizNo());
            vo.setRemark(row.getRemark());
            vo.setCreatedAt(row.getCreatedAt() == null ? null : TIME_FORMATTER.format(row.getCreatedAt()));
            list.add(vo);
        }
        return new PageResult<>(total, pageQuery.getPageNum(), pageQuery.getPageSize(), list);
    }

    private Integer requireUserId(HttpSession session) {
        Object value = session == null ? null : session.getAttribute(SessionKeys.USER_ID);
        if (value == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        return (Integer) value;
    }
}
