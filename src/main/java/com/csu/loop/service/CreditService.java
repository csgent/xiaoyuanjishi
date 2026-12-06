package com.csu.loop.service;

/**
 * 诚信积分变更服务。
 *
 * <p>加减分与流水写入必须发生在调用方事务内；同一用户同一规则同一业务单号
 * 只生效一次，用于保证核销、超时等流程重试时不会重复加减分。</p>
 */
public interface CreditService {

    /**
     * 变更诚信积分并写入流水。
     *
     * @param userId      用户id
     * @param changeValue 变动值，正数加分、负数扣分
     * @param ruleCode    规则编码，对应 t_credit_rule.rule_code
     * @param bizNo       关联业务单号
     * @param remark      流水备注
     */
    void change(Integer userId, int changeValue, String ruleCode, String bizNo, String remark);
}