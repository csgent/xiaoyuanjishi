package com.csu.loop.service;

/**
 * 健康检查服务，仅用于验证分层调用链，不包含业务逻辑。
 */
public interface HealthService {

    void check();
}