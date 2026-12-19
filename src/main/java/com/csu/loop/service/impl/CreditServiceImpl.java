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
 * 诚信积分变更实现。
 *
 * <p>先用 uk_credit_biz 做原子占位，只有占位成功的这一次才原子自增用户积分并回填流水余额。
 * 整个方法必须在调用方事务内执行：后续写流水等其他步骤失败时，占位与自增一起回滚。</p>
 */
@Service
public class CreditServiceImpl implements CreditService {

    private static final int BIZ_NO_MAX_LENGTH = 64;
    private static final int RULE_CODE_MAX_LENGTH = 30;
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

        // 原子占位：不能再先 count 再判断，否则并发请求会都通过检查而重复加分。
        CreditLog creditLog = new CreditLog();
        creditLog.setUserId(userId);
        creditLog.setChangeValue(changeValue);
        creditLog.setAfterValue(0);
        creditLog.setRuleCode(safeRuleCode);
        creditLog.setBizNo(safeBizNo);
        creditLog.setRemark(truncate(remark, REMARK_MAX_LENGTH));
        if (creditLogMapper.insertIgnore(creditLog) == 0) {
            // 唯一索引 uk_credit_biz 冲突：同一业务事实已生效过，本次不重复加分。
            return;
        }
        if (creditLog.getId() == null) {
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "积分流水写入失败");
        }

        // 数据库内原子自增，禁止“查出来加一再写回”；成功后实时余额才可安全读取。
        if (userMapper.addCreditScore(userId, changeValue) != 1) {
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "积分更新失败");
        }
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "积分账户不存在");
        }
        creditLogMapper.updateAfterValue(creditLog.getId(), user.getCreditScore());
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() <= maxLength ? trimmed : trimmed.substring(0, maxLength);
    }
}
