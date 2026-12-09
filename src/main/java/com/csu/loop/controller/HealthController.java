package com.csu.loop.controller;

import com.csu.loop.common.Result;
import com.csu.loop.service.HealthService;
import com.csu.loop.vo.HealthVo;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 健康检查接口，用于验证 Web 容器、Spring MVC 与 JSON 序列化链路。
 */
@RestController
@RequestMapping("/api")
public class HealthController {

    private final HealthService healthService;

    public HealthController(HealthService healthService) {
        this.healthService = healthService;
    }

    @GetMapping(value = "/health", produces = MediaType.APPLICATION_JSON_VALUE)
    public Result<HealthVo> health() {
        return Result.success(healthService.check());
    }
}