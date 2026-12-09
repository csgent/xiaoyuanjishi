package com.csu.loop.service;

import com.csu.loop.vo.HealthVo;

/**
 * 健康检查服务，用于验证 Web 容器、Spring 容器与数据库连接链路。
 */
public interface HealthService {

    /**
     * 执行一次数据库探测并返回健康状态。
     */
    HealthVo check();
}