package com.csu.loop.common.util;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.ResultCode;
import com.csu.loop.mapper.CreditLogMapper;
import com.csu.loop.po.CreditLog;
import org.springframework.beans.factory.InitializingBean;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * 积分规则引擎（P-02-07 / M07）。
 *
 * <p>规则分值来自数据字典（t_credit_log 中 user_id=0、biz_no=RULE_DICT 的记录），
 * 启动时一次性加载到内存 Map；未命中规则编码直接抛 SYS_ERROR，不得静默返回 0，
 * 也不允许把分值硬编码在 switch 里。修改字典后重启生效。</p>
 */
@Component
public class CreditRuleEngine implements InitializingBean {

    private static final String RULE_DICT_BIZ_NO = "RULE_DICT";

    private final CreditLogMapper creditLogMapper;
    private volatile Map<String, Integer> rules = Collections.emptyMap();

    public CreditRuleEngine(CreditLogMapper creditLogMapper) {
        this.creditLogMapper = creditLogMapper;
    }

    /**
     * 启动时加载规则字典；加载失败只记录告警，首次取分时会因规则缺失而报错。
     */
    @Override
    public void afterPropertiesSet() {
        Map<String, Integer> loaded = new LinkedHashMap<>();
        List<CreditLog> dict = creditLogMapper.selectRuleDict(RULE_DICT_BIZ_NO);
        if (dict != null) {
            for (CreditLog rule : dict) {
                if (rule.getRuleCode() != null && rule.getChangeValue() != null) {
                    loaded.put(rule.getRuleCode(), rule.getChangeValue());
                }
            }
        }
        rules = Collections.unmodifiableMap(loaded);
    }

    /**
     * 取规则分值；规则不存在时抛 SYS_ERROR。
     */
    public int delta(String ruleCode) {
        if (ruleCode == null || ruleCode.trim().isEmpty()) {
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "积分规则编码不能为空");
        }
        Integer value = rules.get(ruleCode);
        if (value == null) {
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "积分规则未配置：" + ruleCode);
        }
        return value;
    }

    /**
     * 当前已加载的规则数量，供健康检查与测试使用。
     */
    public int ruleCount() {
        return rules.size();
    }
}