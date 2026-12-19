package com.csu.loop.service;

import com.csu.loop.common.PageResult;
import com.csu.loop.dto.OperLogQuery;
import com.csu.loop.vo.OperLogVO;

/**
 * 操作日志查询与导出。
 */
public interface OperLogService {

    /**
     * 分页查询操作日志，未传时间时默认近七天。
     */
    PageResult<OperLogVO> query(OperLogQuery query);

    /**
     * 按与列表相同的筛选条件导出全部匹配日志为 xlsx 字节。
     */
    byte[] exportExcel(OperLogQuery query);
}
