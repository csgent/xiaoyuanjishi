package com.csu.loop.service.impl;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.ResultCode;
import com.csu.loop.common.SessionKeys;
import com.csu.loop.dto.CreditAppealRequest;
import com.csu.loop.mapper.OperLogMapper;
import com.csu.loop.mapper.UserMapper;
import com.csu.loop.po.OperLog;
import com.csu.loop.po.User;
import com.csu.loop.service.CreditAppealService;
import com.csu.loop.vo.CreditAppealVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 申诉持久化实现。不修改积分，等候管理员人工审核。
 */
@Service
public class CreditAppealServiceImpl implements CreditAppealService {

    private static final String OPER_TYPE = "CREDIT_APPEAL";
    private static final int USER_NAME_MAX_LENGTH = 30;
    private static final int OPER_DESC_MAX_LENGTH = 255;
    private static final int CLIENT_IP_MAX_LENGTH = 50;
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final UserMapper userMapper;
    private final OperLogMapper operLogMapper;

    public CreditAppealServiceImpl(UserMapper userMapper, OperLogMapper operLogMapper) {
        this.userMapper = userMapper;
        this.operLogMapper = operLogMapper;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CreditAppealVO submit(HttpSession session, CreditAppealRequest request,
                                 HttpServletRequest httpRequest) {
        Integer userId = requireUserId(session);
        if (request == null || request.getReason() == null || request.getReason().trim().isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "申诉理由不能为空");
        }
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户不存在或未登录");
        }

        OperLog log = new OperLog();
        log.setUserId(userId);
        log.setUserName(truncate(displayName(user), USER_NAME_MAX_LENGTH));
        log.setRole(user.getRole());
        log.setOperType(OPER_TYPE);
        log.setOperDesc(buildDescription(request));
        log.setClientIp(httpRequest == null ? null
                : truncate(httpRequest.getRemoteAddr(), CLIENT_IP_MAX_LENGTH));
        operLogMapper.insert(log);
        if (log.getId() == null) {
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "申诉提交失败");
        }

        LocalDateTime now = LocalDateTime.now();
        CreditAppealVO vo = new CreditAppealVO();
        vo.setId(log.getId());
        vo.setOperType(OPER_TYPE);
        vo.setStatus("PENDING");
        vo.setAccepted(Boolean.TRUE);
        vo.setMessage("申诉已提交，待管理员处理");
        vo.setCreatedAt(TIME_FORMATTER.format(now));
        return vo;
    }

    private String displayName(User user) {
        String nickname = user.getNickname();
        if (nickname != null && !nickname.trim().isEmpty()) {
            return nickname.trim();
        }
        return user.getAccount() == null ? "" : user.getAccount().trim();
    }

    private String buildDescription(CreditAppealRequest request) {
        StringBuilder desc = new StringBuilder("积分申诉：");
        if (request.getCreditLogId() != null) {
            desc.append("流水#").append(request.getCreditLogId()).append("；");
        }
        if (request.getBizNo() != null && !request.getBizNo().trim().isEmpty()) {
            desc.append("业务单号=").append(request.getBizNo().trim()).append("；");
        }
        if (request.getRuleCode() != null && !request.getRuleCode().trim().isEmpty()) {
            desc.append("规则=").append(request.getRuleCode().trim()).append("；");
        }
        desc.append("理由=").append(request.getReason().trim());
        if (request.getEvidence() != null && !request.getEvidence().trim().isEmpty()) {
            desc.append("；凭证=").append(request.getEvidence().trim());
        }
        return truncate(desc.toString(), OPER_DESC_MAX_LENGTH);
    }

    private Integer requireUserId(HttpSession session) {
        Object value = session == null ? null : session.getAttribute(SessionKeys.USER_ID);
        if (value == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        return (Integer) value;
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
