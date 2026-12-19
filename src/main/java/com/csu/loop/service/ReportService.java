package com.csu.loop.service;

import com.csu.loop.dto.ReportHandleRequest;
import jakarta.servlet.http.HttpSession;

/**
 * 举报处置服务。
 */
public interface ReportService {

    /**
     * 管理员处置举报：成立则扣发布人分并下架物品，不成立则关闭举报并通知举报人。
     */
    void handle(HttpSession session, Integer reportId, ReportHandleRequest request);
}
