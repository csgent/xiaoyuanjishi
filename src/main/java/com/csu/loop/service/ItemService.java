package com.csu.loop.service;

import com.csu.loop.common.PageQuery;
import com.csu.loop.common.PageResult;
import com.csu.loop.dto.ItemRequest;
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
     * 物品详情，已删除物品按不存在处理。
     */
    ItemDetailVO detail(Integer itemId);

    /**
     * 管理员待审核物品分页，每页 12 条。
     */
    PageResult<MyItemVO> listPending(PageQuery query);

    /**
     * 管理员审核：通过置为在售，驳回置为已下架。仅待审核物品可审核。
     */
    void audit(Integer itemId, Boolean approved);
}