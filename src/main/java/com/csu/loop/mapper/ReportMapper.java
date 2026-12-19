package com.csu.loop.mapper;

import com.csu.loop.po.Report;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Param;

/**
 * t_report 数据访问。
 */
public interface ReportMapper {

    /**
     * 按主键查询举报。
     */
    Report selectById(@Param("id") Integer id);

    /**
     * 查询某个物品下所有待处理举报，按举报编号升序，用于单条驳回时写举报关联。
     */
    List<Report> selectPendingItemReports(@Param("itemId") Integer itemId);

    /**
     * 条件更新举报状态：只有原状态匹配时才更新并回填处置人、处置意见和处置时间。
     */
    int markHandled(@Param("id") Integer id,
                    @Param("fromStatus") Integer fromStatus,
                    @Param("toStatus") Integer toStatus,
                    @Param("handleUser") String handleUser,
                    @Param("handleRemark") String handleRemark,
                    @Param("handledAt") LocalDateTime handledAt);
}
