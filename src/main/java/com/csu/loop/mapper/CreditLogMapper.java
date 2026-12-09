package com.csu.loop.mapper;

import com.csu.loop.po.CreditLog;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * t_credit_log 数据访问。
 */
public interface CreditLogMapper {

    /**
     * 新增积分流水，回填自增主键。
     */
    int insert(CreditLog creditLog);

    /**
     * 统计同一用户同一规则同一业务单号下的流水条数，用于防止重复加减分。
     */
    int countByBizNo(@Param("userId") Integer userId,
                     @Param("ruleCode") String ruleCode,
                     @Param("bizNo") String bizNo);

    /**
     * 读取积分规则字典：t_credit_log 中 user_id=0 且 biz_no=RULE_DICT 的记录。
     *
     * @param bizNo 规则字典业务单号，固定为 RULE_DICT
     */
    List<CreditLog> selectRuleDict(@Param("bizNo") String bizNo);
}