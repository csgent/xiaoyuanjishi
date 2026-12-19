package com.csu.loop.service.impl;

import com.csu.loop.aspect.OperLogContext;
import com.csu.loop.aspect.annotation.OperLog;
import com.csu.loop.common.BusinessException;
import com.csu.loop.common.ItemStatus;
import com.csu.loop.common.ResultCode;
import com.csu.loop.common.SessionKeys;
import com.csu.loop.common.util.CreditRuleEngine;
import com.csu.loop.dto.ReportHandleRequest;
import com.csu.loop.mapper.ItemMapper;
import com.csu.loop.mapper.OperLogMapper;
import com.csu.loop.mapper.ReportMapper;
import com.csu.loop.mapper.UserMapper;
import com.csu.loop.po.Item;
import com.csu.loop.po.Report;
import com.csu.loop.po.User;
import com.csu.loop.service.CreditService;
import com.csu.loop.service.NotificationService;
import com.csu.loop.service.ReportService;
import jakarta.servlet.http.HttpSession;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 举报处置服务实现。
 *
 * <p>成立的举报与物品下架、发布人扣分在同一事务内完成，并通知举报人与物品发布人；
 * 不成立的举报置为驳回并通知举报人。管理员仅作为处置人记录，积分变更只作用于物品发布人。</p>
 */
@Service
public class ReportServiceImpl implements ReportService {

    private static final int REPORT_PENDING = 0;
    private static final int REPORT_ESTABLISHED = 1;
    private static final int REPORT_DISMISSED = 2;
    private static final int REASON_MAX_LENGTH = 255;
    private static final int OPERATOR_NAME_MAX_LENGTH = 30;
    private static final int OPER_DESC_MAX_LENGTH = 255;
    private static final int CREDIT_REMARK_MAX_LENGTH = 255;
    private static final String REPORT_VALID_RULE = "REPORT_VALID";
    private static final String REPORT_RESULT_TEMPLATE = "REPORT_RESULT";
    private static final String REPORT_ACCEPTED_TEMPLATE = "REPORT_ACCEPTED";

    private final UserMapper userMapper;
    private final ReportMapper reportMapper;
    private final ItemMapper itemMapper;
    private final CreditService creditService;
    private final CreditRuleEngine creditRuleEngine;
    private final NotificationService notificationService;

    public ReportServiceImpl(UserMapper userMapper,
                             ReportMapper reportMapper,
                             ItemMapper itemMapper,
                             CreditService creditService,
                             CreditRuleEngine creditRuleEngine,
                             OperLogMapper operLogMapper,
                             NotificationService notificationService) {
        this.userMapper = userMapper;
        this.reportMapper = reportMapper;
        this.itemMapper = itemMapper;
        this.creditService = creditService;
        this.creditRuleEngine = creditRuleEngine;
        this.notificationService = notificationService;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @OperLog(operType = "REPORT_HANDLE", operDesc = "举报处置")
    public void handle(HttpSession session, Integer reportId, ReportHandleRequest request) {
        Integer adminId = requireUserId(session);
        if (reportId == null) {
            throw param("举报编号不能为空");
        }
        if (request == null || request.getAccepted() == null) {
            throw param("处置结论不能为空");
        }
        String reason = trimToNull(request.getReason());
        if (reason == null) {
            throw param("处置理由不能为空");
        }
        if (reason.length() > REASON_MAX_LENGTH) {
            throw param("处置理由不能超过255字");
        }
        Report report = reportMapper.selectById(reportId);
        if (report == null) {
            throw new BusinessException(ResultCode.REPORT_NOT_FOUND);
        }
        if (report.getStatus() == null || report.getStatus() != REPORT_PENDING) {
            throw new BusinessException(ResultCode.REPORT_STATUS_INVALID, "举报已处置，请勿重复操作");
        }
        User admin = userMapper.selectById(adminId);
        if (admin == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        String adminAccount = truncateText(admin.getAccount(), OPERATOR_NAME_MAX_LENGTH);
        LocalDateTime now = LocalDateTime.now();
        if (Boolean.TRUE.equals(request.getAccepted())) {
            accept(admin, adminAccount, report, reason, now);
        } else {
            dismiss(admin, adminAccount, report, reason, now);
        }
    }

    /**
     * 举报成立：举报置为已处置(1)，发布人按规则扣分，物品下架。
     */
    private void accept(User admin, String adminAccount, Report report,
                        String reason, LocalDateTime now) {
        if (!"item".equalsIgnoreCase(report.getTargetType()) || report.getTargetId() == null) {
            throw param("仅支持处置物品类举报");
        }
        Item item = itemMapper.selectById(report.getTargetId());
        if (item == null) {
            throw new BusinessException(ResultCode.ITEM_NOT_FOUND);
        }
        Integer ownerId = item.getOwnerId();
        if (ownerId == null || userMapper.selectById(ownerId) == null) {
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "物品发布人不存在，无法处置");
        }
        if (reportMapper.markHandled(report.getId(), REPORT_PENDING, REPORT_ESTABLISHED,
                adminAccount, reason, now) != 1) {
            throw new BusinessException(ResultCode.REPORT_STATUS_INVALID, "举报已处置，请勿重复操作");
        }

        int deduction = creditRuleEngine.delta(REPORT_VALID_RULE);
        creditService.change(ownerId, deduction, REPORT_VALID_RULE,
                "REPORT_" + report.getId(),
                truncateText("举报#" + report.getId() + "成立：" + reason, CREDIT_REMARK_MAX_LENGTH));

        int previousStatus = item.getStatus() == null ? -1 : item.getStatus();
        boolean alreadyDeleted = Integer.valueOf(1).equals(item.getIsDeleted())
                || previousStatus == ItemStatus.DELETED;
        int finalStatus = previousStatus;
        if (!alreadyDeleted && previousStatus != ItemStatus.OFF_SHELF) {
            if (itemMapper.updateStatus(item.getId(), previousStatus, ItemStatus.OFF_SHELF) != 1) {
                throw new BusinessException(ResultCode.ITEM_STATUS_INVALID, "物品状态已变化，请刷新后重试");
            }
            finalStatus = ItemStatus.OFF_SHELF;
        }

        writeOperLog(admin, "REPORT_HANDLE", "举报#" + report.getId() + "处置成立；物品#"
                + item.getId() + "状态" + previousStatus + "→" + finalStatus + "；发布人#"
                + ownerId + "扣" + Math.abs(deduction) + "分；处置理由：" + reason);
        writeOperLog(admin, "ITEM_OFF_SHELF", "举报#" + report.getId() + "成立，物品#"
                + item.getId() + "已下架（当前状态" + finalStatus + "）；发布人#" + ownerId
                + "扣" + Math.abs(deduction) + "分；处置理由：" + reason);

        String title = trimToNull(item.getTitle());
        Map<String, String> variables = new HashMap<>();
        variables.put("reportId", String.valueOf(report.getId()));
        variables.put("target", title == null ? "「#" + item.getId() + "」" : "「" + title + "」");
        variables.put("reason", reason);
        String bizNo = "REPORT_" + report.getId();
        notificationService.send(report.getReporterId(), REPORT_ACCEPTED_TEMPLATE, bizNo, variables);
        notificationService.send(ownerId, REPORT_ACCEPTED_TEMPLATE, bizNo, variables);
    }

    /**
     * 举报不成立：举报置为驳回(2)，写处置流水并通知举报人。
     */
    private void dismiss(User admin, String adminAccount, Report report,
                         String reason, LocalDateTime now) {
        if (reportMapper.markHandled(report.getId(), REPORT_PENDING, REPORT_DISMISSED,
                adminAccount, reason, now) != 1) {
            throw new BusinessException(ResultCode.REPORT_STATUS_INVALID, "举报已处置，请勿重复操作");
        }
        writeOperLog(admin, "REPORT_HANDLE", "举报#" + report.getId()
                + "处置不成立，关闭举报（状态0→2）；被举报对象：" + report.getTargetType()
                + "#" + report.getTargetId() + "；处置理由：" + reason);
        if (report.getReporterId() != null) {
            Map<String, String> variables = new HashMap<>();
            variables.put("reportId", String.valueOf(report.getId()));
            variables.put("reason", reason);
            notificationService.send(report.getReporterId(), REPORT_RESULT_TEMPLATE,
                    "REPORT_" + report.getId(), variables);
        }
    }

    private Integer requireUserId(HttpSession session) {
        Object userId = session == null ? null : session.getAttribute(SessionKeys.USER_ID);
        if (!(userId instanceof Integer)) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        return (Integer) userId;
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String truncateText(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() <= maxLength ? trimmed : trimmed.substring(0, maxLength);
    }

    private void writeOperLog(User admin, String operType, String operDesc) {
        OperLogContext.record(admin, operType, truncateText(operDesc, OPER_DESC_MAX_LENGTH));
    }

    private BusinessException param(String message) {
        return new BusinessException(ResultCode.PARAM_ERROR, message);
    }
}
