package com.csu.loop.service;

import com.csu.loop.dto.ReviewRequest;
import com.csu.loop.vo.ReviewVO;
import jakarta.servlet.http.HttpSession;

/**
 * 流转单评价服务。
 */
public interface ReviewService {

    /**
     * API-29 提交评价：完成后评价一次，按规则给被评价人加分，7 天内同一对用户不重复计分。
     */
    ReviewVO submit(HttpSession session, ReviewRequest request);
}
