package com.csu.loop.service;

import com.csu.loop.common.PageQuery;
import com.csu.loop.common.PageResult;
import com.csu.loop.dto.OrderConsignRequest;
import com.csu.loop.dto.OrderExchangeRequest;
import com.csu.loop.vo.OrderVO;
import jakarta.servlet.http.HttpSession;

/**
 * 双模式流转服务：发起交换、发起寄售、确认、取消与我的流转单。
 *
 * <p>物品锁定与解锁全部使用条件更新，任何一步失败都由事务整体回滚。</p>
 */
public interface OrderService {

    /**
     * API-10 发起交换：锁定目标物品与本人换出物品，写入待确认流转单。
     */
    OrderVO exchange(HttpSession session, OrderExchangeRequest request);

    /**
     * API-11 发起寄售：只锁定目标物品，写入待确认流转单。
     */
    OrderVO consign(HttpSession session, OrderConsignRequest request);

    /**
     * API-12 确认：仅接收方可将待确认流转单置为已确认。
     */
    void confirm(HttpSession session, Integer orderId);

    /**
     * API-13 取消：参与方将未完成流转单置为已取消，并在同一事务内成对解锁物品。
     */
    void cancel(HttpSession session, Integer orderId, String reason);

    /**
     * 系统结束路径：将待面交流转单置为违约关闭，并在同一事务内成对解锁物品。
     *
     * <p>供 M05 的预约超时扫描任务与后台违约处理复用，保证超时、违约与取消
     * 三条结束路径使用同一套条件更新解锁逻辑。</p>
     */
    void closeAsBreach(Integer orderId, String reason);

    /**
     * 系统结束路径的非抛异常版本：成功关闭并成对解锁返回 true，
     * 流转单已不在可违约状态时返回 false，供预约超时扫描逐条处理。
     */
    boolean tryCloseAsBreach(Integer orderId, String reason);

    /**
     * 完成面交流转：仅待面交流转单可置为已完成，并记录完成时间。
     *
     * <p>由核销流程在预约状态条件更新成功后调用，同一事务内完成流转单收尾。</p>
     */
    void complete(Integer orderId);

    /**
     * 超时未确认自动取消：关闭创建时间早于阈值的待确认流转单，并成对解锁物品。
     *
     * <p>供定时任务批量调用；单批最多处理 {@code limit} 条，返回实际关闭数量。
     * 复用与人工取消相同的 close + releaseItems 路径，不另写解锁逻辑。</p>
     */
    int cancelExpired(int timeoutMinutes, int limit);

    /**
     * API-14 我的流转单：查询本人作为发起方或接收方的流转单。
     */
    PageResult<OrderVO> listMine(HttpSession session, Integer status, PageQuery query);
}