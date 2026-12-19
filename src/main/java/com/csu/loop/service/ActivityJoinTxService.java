package com.csu.loop.service;

/**
 * 报名落库事务边界；独立 Bean 以保证 Redis 路径调用时事务代理生效。
 */
public interface ActivityJoinTxService {

    /**
     * 在同一事务中原子占用数据库名额并写报名记录。
     *
     * @return false 表示数据库名额不足，true 表示名额和报名记录均写入成功
     */
    boolean joinByDatabase(Integer activityId, Integer userId);
}
