package com.csu.loop.service.impl;

import com.csu.loop.service.HealthService;
import org.springframework.stereotype.Service;

/**
 * 健康检查实现。当前没有业务判断，保留 Service 层以统一分层。
 */
@Service
public class HealthServiceImpl implements HealthService {

    @Override
    public void check() {
        // 健康检查无业务逻辑
    }
}