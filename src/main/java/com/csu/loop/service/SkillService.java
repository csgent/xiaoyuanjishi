package com.csu.loop.service;

import com.csu.loop.common.PageResult;
import com.csu.loop.dto.SkillInviteRequest;
import com.csu.loop.dto.SkillPublishRequest;
import com.csu.loop.vo.SkillCardVO;
import com.csu.loop.vo.SkillDetailVO;
import jakarta.servlet.http.HttpSession;

/**
 * 技能交换服务（API-15/16/17/18）。
 *
 * <p>技能交换不生成流转单、不涉及核销与金额；匹配度只在查询时计算，
 * 不落库，标签一改立即生效。</p>
 */
public interface SkillService {

    /**
     * API-15 发布技能。
     *
     * <p>offer_tags 与 need_tags 不可同时为空；单组标签不超过 8 个；
     * 标签去重、trim、过滤敏感词。</p>
     *
     * @return 新技能 id
     */
    Integer publish(HttpSession session, SkillPublishRequest request);

    /**
     * API-16 技能大厅分页列表。
     *
     * <p>先按当前用户实时匹配度降序（2 双向、1 单向、0 无），
     * 同分按发布时间倒序；不含本人技能。</p>
     */
    PageResult<SkillCardVO> hall(HttpSession session, int pageNum, int pageSize);

    /**
     * API-17 技能详情。
     */
    SkillDetailVO detail(HttpSession session, Integer id);

    /**
     * API-18 发起互换邀约。
     *
     * <p>校验发起人存在可提供技能后，插入邀约记录（t_oper_log）并给
     * 对方发送站内消息（t_message）。</p>
     */
    void invite(HttpSession session, Integer id, SkillInviteRequest request);
}
