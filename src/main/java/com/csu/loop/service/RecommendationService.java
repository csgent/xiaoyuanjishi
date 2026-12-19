package com.csu.loop.service;

import com.csu.loop.dto.BehaviorTrackRequest;
import com.csu.loop.vo.HomeRecommendationVO;
import com.csu.loop.vo.TrackResultVO;
import jakarta.servlet.http.HttpSession;

/**
 * API-34 首页推荐与 API-35 行为上报服务。
 */
public interface RecommendationService {

    /**
     * 首页推荐：行为个性化推荐，冷启动或 Redis 异常时回落本校区热门榜。
     */
    HomeRecommendationVO home(HttpSession session);

    /**
     * 上报浏览、收藏或发布行为，按标签累计权重并刷新 30 天过期时间。
     */
    TrackResultVO track(HttpSession session, BehaviorTrackRequest request);
}
