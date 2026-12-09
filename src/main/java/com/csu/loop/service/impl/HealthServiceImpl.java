package com.csu.loop.service.impl;

import com.csu.loop.service.HealthService;
import com.csu.loop.vo.HealthVo;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;

/**
 * 健康检查实现：每次调用执行一次 select 1，确认数据库真实可达。
 */
@Service
public class HealthServiceImpl implements HealthService {

    private static final Log LOG = LogFactory.getLog(HealthServiceImpl.class);

    private final JdbcTemplate jdbcTemplate;

    public HealthServiceImpl(DataSource dataSource) {
        this.jdbcTemplate = new JdbcTemplate(dataSource);
    }

    @Override
    public HealthVo check() {
        try {
            jdbcTemplate.queryForObject("select 1", Integer.class);
            return new HealthVo("up");
        } catch (DataAccessException exception) {
            LOG.warn("health check db probe failed: " + exception.getMessage());
            return new HealthVo("down");
        }
    }
}