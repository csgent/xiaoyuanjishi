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
     * 依赖 uk_credit_biz 原子占位：同一 user_id + rule_code + biz_no 仅首次插入成功。
     * INSERT IGNORE 在唯一键冲突时返回 0，不抛异常，也不影响外层事务。
     */
    int insertIgnore(CreditLog creditLog);

    /**
     * 原子占位成功后，按流水主键回填实际到账余额。
     */
    int updateAfterValue(@Param("id") Long id, @Param("afterValue") Integer afterValue);

    /**
     * 当前用户积分流水总数。
     */
    long countByUserId(@Param("userId") Integer userId);

    /**
     * 统计用户的历史违规次数：负向积分流水条数。
     */
    int countViolationsByUser(@Param("userId") Integer userId);

    /**
     * 当前用户积分流水，按时间倒序分页。
     */
    List<CreditLog> selectPageByUserId(@Param("userId") Integer userId,
                                       @Param("offset") long offset,
                                       @Param("pageSize") int pageSize);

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
