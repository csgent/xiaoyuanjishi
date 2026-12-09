package com.csu.loop.vo;

/**
 * 健康检查返回数据。
 *
 * <p>db 取自一次 select 1 的真实结果：数据库可达为 up，不可达为 down。</p>
 */
public class HealthVo {

    private final String db;

    public HealthVo(String db) {
        this.db = db;
    }

    public String getDb() {
        return db;
    }
}