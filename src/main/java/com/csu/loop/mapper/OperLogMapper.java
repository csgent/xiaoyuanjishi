package com.csu.loop.mapper;

import com.csu.loop.po.OperLog;

/**
 * t_oper_log 数据访问。
 *
 * <p>只做写入：技能互换邀约等关键动作留痕，供后台审计查询。</p>
 */
public interface OperLogMapper {

    /**
     * 新增操作日志，回填自增主键。
     */
    int insert(OperLog log);
}
