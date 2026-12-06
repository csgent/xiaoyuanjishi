package com.csu.loop.service.impl;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.ResultCode;
import com.csu.loop.mapper.CreditLogMapper;
import com.csu.loop.mapper.UserMapper;
import com.csu.loop.po.CreditLog;
import com.csu.loop.po.User;
import com.csu.loop.service.CreditService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 诚信积分变更实现：先查重再加分，最后按变更后的余额写流水。
 */
@Service
public class CreditServiceImpl implements CreditService {

    private static final int BIZ_NO_MAX_LENGTH = 64;
    private static final int RULE_CODE_MAX_LENGTH = 32;
    private static final int REMARK_MAX_LENGTH = 255;

    private final UserMapper userMapper;
    private final CreditLogMapper creditLogMapper;

    public CreditServiceImpl(UserMapper userMapper, CreditLogMapper creditLogMapper) {
        this.userMapper = userMapper;
        this.creditLogMapper = creditLogMapper;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void change(Integer userId, int changeValue, String ruleCode, String bizNo, String remark) {
        if (userId == null || changeValue == 0) {
            return;
        }
        if (ruleCode == null || ruleCode.trim().isEmpty()) {
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "积分规则不能为空");
        }
        String safeBizNo = truncate(bizNo, BIZ_NO_MAX_LENGTH);
        String safeRuleCode = truncate(ruleCode.trim(), RULE_CODE_MAX_LENGTH);
        if (safeBizNo != null && creditLogMapper.countByBizNo(userId, safeRuleCode, safeBizNo) > 0) {
            return;
        }
        if (userMapper.addCreditScore(userId, changeValue) != 1) {
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "积分更新失败");
        }
        User user = userMapper.selectById(userId);
        CreditLog creditLog = new CreditLog();
        creditLog.setUserId(userId);
        creditLog.setChangeValue(changeValue);
        creditLog.setAfterValue(user == null ? null : user.getCreditScore());
        creditLog.setRuleCode(safeRuleCode);
        creditLog.setBizNo(safeBizNo);
        creditLog.setRemark(truncate(remark, REMARK_MAX_LENGTH));
        creditLogMapper.insert(creditLog);
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() <= maxLength ? trimmed : trimmed.substring(0, maxLength);
    }
}