package com.csu.loop.controller;

import com.csu.loop.common.Result;
import com.csu.loop.dto.BehaviorTrackRequest;
import com.csu.loop.service.RecommendationService;
import com.csu.loop.vo.HomeRecommendationVO;
import com.csu.loop.vo.TrackResultVO;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * API-34 首页推荐与 API-35 行为上报接口。
 */
@RestController
@RequestMapping("/api")
public class RecommendationApiController {

    private final RecommendationService recommendationService;

    public RecommendationApiController(RecommendationService recommendationService) {
        this.recommendationService = recommendationService;
    }

    @GetMapping({"/home/recommend", "/home/recommendations"})
    public Result<HomeRecommendationVO> home(HttpSession session) {
        return Result.ok(recommendationService.home(session));
    }

    @PostMapping({"/track", "/behavior/track"})
    public Result<TrackResultVO> track(HttpSession session,
                                       @RequestBody(required = false) BehaviorTrackRequest request) {
        return Result.ok(recommendationService.track(session, request));
    }
}
