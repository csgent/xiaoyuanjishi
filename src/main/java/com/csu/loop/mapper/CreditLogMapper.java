package com.csu.loop.mapper;

import com.csu.loop.po.CreditLog;
import org.apache.ibatis.annotations.Param;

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
}