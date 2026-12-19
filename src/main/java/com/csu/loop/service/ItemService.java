package com.csu.loop.service;

import com.csu.loop.common.PageQuery;
import com.csu.loop.common.PageResult;
import com.csu.loop.dto.ItemAuditRequest;
import com.csu.loop.dto.ItemBatchApproveRequest;
import com.csu.loop.dto.ItemRequest;
import com.csu.loop.dto.ItemRejectRequest;
import com.csu.loop.vo.ItemDetailVO;
import com.csu.loop.vo.MyItemVO;
import jakarta.servlet.http.HttpSession;

/**
 * 物品发布、编辑、上下架、删除与我的物品服务。
 *
 * <p>当前登录用户一律取自会话，资源归属校验在本层完成。</p>
 */
public interface ItemService {

    /**
     * 发布物品，成功后状态为待审核，返回新物品主键。
     */
    Integer publish(HttpSession session, ItemRequest request);

    /**
     * 编辑物品，仅发布人本人可操作。
     */
    void update(HttpSession session, Integer itemId, ItemRequest request);

    /**
     * 上下架：目标状态只接受 1（上架）或 3（下架）。
     */
    void changeStatus(HttpSession session, Integer itemId, Integer targetStatus);

    /**
     * 删除物品：存在进行中的流转单时拒绝，否则置 is_deleted=1。
     */
    void delete(HttpSession session, Integer itemId);

    /**
     * 我的物品分页，每页 12 条，可按状态筛选。
     */
    PageResult<MyItemVO> listMine(HttpSession session, Integer status, PageQuery query);

    /**
     * 物品详情。仅在售物品对所有人可见，其余状态只对发布者本人和管理员可见；
     * 无权限或已删除时按不存在处理。
     */
    ItemDetailVO detail(HttpSession session, Integer itemId);

    /**
     * 管理员待审核物品分页，每页 12 条，按提交时间升序，附带发布人信用分与历史违规次数。
     */
    PageResult<MyItemVO> listPending(PageQuery query);

    /**
     * 管理员单条审核：通过置为在售；驳回等价于单条驳回，必须说明理由。
     */
    void audit(HttpSession session, Integer itemId, ItemAuditRequest request);

    /**
     * 管理员单条驳回：必须说明理由，状态置为 3（下架，默认）或 4（删除），
     * 关闭该物品的待处理举报并通知发布人。
     */
    void reject(HttpSession session, Integer itemId, ItemRejectRequest request);

    /**
     * 管理员批量通过：单事务内逐条条件更新 0→1，任一条失败整体回滚。
     */
    void batchApprove(HttpSession session, ItemBatchApproveRequest request);
}
