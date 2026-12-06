package com.csu.loop.controller;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.PageQuery;
import com.csu.loop.common.PageResult;
import com.csu.loop.common.Result;
import com.csu.loop.common.ResultCode;
import com.csu.loop.common.Role;
import com.csu.loop.dto.DonationApplyRequest;
import com.csu.loop.dto.DonationReviewRequest;
import com.csu.loop.security.RequireRole;
import com.csu.loop.service.DonationService;
import com.csu.loop.vo.DonationCredentialVO;
import com.csu.loop.vo.DonationVO;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.io.OutputStream;

/**
 * 捐赠接口。只做参数接收与校验、调用 Service、封装 Result，不做业务判断。
 *
 * <p>社团专属接口用 {@link RequireRole} 拦截非社团会话；社团与申请记录的
 * club_id 归属校验在 Service 层完成，拦截器只是第一道门禁。</p>
 */
@RestController
@RequestMapping({"/api/donations", "/api/donation"})
public class DonationApiController {

    private final DonationService donationService;

    public DonationApiController(DonationService donationService) {
        this.donationService = donationService;
    }

    /**
     * API-23 提交捐赠申请：物品须属于本人且在售，申请后物品锁定。
     */
    @PostMapping
    public Result<DonationVO> apply(@RequestBody(required = false) DonationApplyRequest body,
                                    HttpSession session) {
        if (body == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "请求体不能为空");
        }
        return Result.ok(donationService.apply(session, body));
    }

    /**
     * API-24 本社团待审核捐赠申请列表，每页 12 条。
     */
    @GetMapping("/pending")
    @RequireRole(Role.CLUB)
    public Result<PageResult<DonationVO>> pending(@RequestParam(defaultValue = "1") int pageNum,
                                                  HttpSession session) {
        return Result.ok(donationService.listPending(session, new PageQuery(pageNum, 12)));
    }

    /**
     * API-25 审核捐赠申请：通过生成凭证号，驳回解锁物品；重复审核返回 40002。
     */
    @PostMapping("/{id}/review")
    @RequireRole(Role.CLUB)
    public Result<DonationVO> review(@PathVariable Integer id,
                                     @RequestBody(required = false) DonationReviewRequest body,
                                     HttpSession session) {
        return Result.ok(donationService.review(session, id, body));
    }

    /**
     * API-26 按凭证号查询凭证只读信息，捐赠人学号脱敏。
     */
    @GetMapping("/credential/{credentialNo}")
    public Result<DonationCredentialVO> credential(@PathVariable String credentialNo,
                                                   HttpSession session) {
        return Result.ok(donationService.getCredential(session, credentialNo));
    }

    /**
     * API-26 附：下载凭证 PDF（含验真二维码），直接输出流不落盘。
     */
    @GetMapping("/credential/{credentialNo}/pdf")
    public void downloadCredentialPdf(@PathVariable String credentialNo,
                                      HttpSession session,
                                      HttpServletResponse response) throws IOException {
        byte[] pdf = donationService.renderCredentialPdf(session, credentialNo);
        // 文件名只保留安全字符，防止响应头注入。
        String safeName = credentialNo == null ? "" : credentialNo.trim().replaceAll("[^A-Za-z0-9_-]", "");
        if (safeName.isEmpty()) {
            safeName = "donation-credential";
        }
        response.setContentType("application/pdf");
        response.setHeader("Content-Disposition", "attachment; filename=\"" + safeName + ".pdf\"");
        response.setContentLength(pdf.length);
        OutputStream out = response.getOutputStream();
        out.write(pdf);
        out.flush();
    }
}
