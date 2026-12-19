package com.csu.loop.mapper;

import com.csu.loop.dto.OperLogQuery;
import com.csu.loop.po.OperLog;
import java.util.List;
import org.apache.ibatis.annotations.Param;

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

    /**
     * 异步写入器使用的批量新增，只写入一次 SQL。
     */
    int batchInsert(@Param("list") List<OperLog> logs);

    /**
     * 统计符合筛选条件的日志总数。
     */
    long countByQuery(OperLogQuery query);

    /**
     * 分页查询符合条件的日志。
     */
    List<OperLog> selectPageByQuery(OperLogQuery query);

    /**
     * 不分页查询全部符合条件的日志，用于导出。
     */
    List<OperLog> selectAllByQuery(OperLogQuery query);
}
