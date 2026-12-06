package com.csu.loop.service;

import com.csu.loop.common.PageQuery;
import com.csu.loop.common.PageResult;
import com.csu.loop.dto.DonationApplyRequest;
import com.csu.loop.dto.DonationReviewRequest;
import com.csu.loop.vo.DonationCredentialVO;
import com.csu.loop.vo.DonationVO;
import jakarta.servlet.http.HttpSession;

/**
 * 捐赠申请与凭证服务。
 */
public interface DonationService {

    /**
     * API-23 提交捐赠申请：校验物品属于本人且在售，锁定物品并创建待审核记录。
     */
    DonationVO apply(HttpSession session, DonationApplyRequest request);

    /**
     * API-24 本社团待审核捐赠申请列表。
     */
    PageResult<DonationVO> listPending(HttpSession session, PageQuery query);

    /**
     * API-25 社团审核捐赠申请：通过生成凭证号并发通知，驳回解锁物品并发通知。
     */
    DonationVO review(HttpSession session, Integer donationId, DonationReviewRequest request);

    /**
     * API-26 按凭证号查询只读凭证信息，捐赠人学号脱敏。
     */
    DonationCredentialVO getCredential(HttpSession session, String credentialNo);

    /**
     * 按凭证号渲染捐赠凭证 PDF（含验真二维码），直接返回字节流，不落盘。
     */
    byte[] renderCredentialPdf(HttpSession session, String credentialNo);
}
