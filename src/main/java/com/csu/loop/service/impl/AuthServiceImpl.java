package com.csu.loop.service.impl;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.ResultCode;
import com.csu.loop.common.SessionKeys;
import com.csu.loop.common.cache.LoginAttemptStore;
import com.csu.loop.mapper.UserMapper;
import com.csu.loop.po.User;
import com.csu.loop.security.PasswordEncoder;
import com.csu.loop.service.AuthService;
import com.csu.loop.vo.LoginUserVo;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 登录态服务实现。
 *
 * <p>密码校验只通过 {@link PasswordEncoder#matches} 完成。连续失败 5 次后锁定
 * 15 分钟，第 6 次请求返回 {@link ResultCode#ACCOUNT_LOCKED}；失败计数写入
 * Redis（key {@code login:fail:{账号}}），多实例部署共享同一份状态。</p>
 */
@Service
public class AuthServiceImpl implements AuthService {

    private static final int NORMAL_STATUS = 1;

    /**
     * 8-20 位可见 ASCII 字符，且同时包含字母与数字。
     */
    private static final Pattern PASSWORD_PATTERN =
            Pattern.compile("^(?=.*[A-Za-z])(?=.*[0-9])[\\x21-\\x7E]{8,20}$");

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final LoginAttemptStore loginAttemptStore;

    public AuthServiceImpl(UserMapper userMapper, PasswordEncoder passwordEncoder,
                           LoginAttemptStore loginAttemptStore) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.loginAttemptStore = loginAttemptStore;
    }

    @Override
    public LoginUserVo login(String account, String password, HttpServletRequest request) {
        String rawAccount = account == null ? "" : account.trim();
        String lockKey = rawAccount.toLowerCase(Locale.ROOT);

        User user = userMapper.selectByAccount(rawAccount);
        if (user == null) {
            // 不为不存在的账号保留失败计数，避免任意账号撑大内存；对外仍是同一个错误码
            throw new BusinessException(ResultCode.LOGIN_FAILED);
        }
        if (!Integer.valueOf(NORMAL_STATUS).equals(user.getStatus())) {
            throw new BusinessException(ResultCode.ACCOUNT_DISABLED);
        }
        // 停用账号优先返回 10004，再判断是否处于登录锁定期。
        loginAttemptStore.ensureNotLocked(lockKey);
        if (!passwordEncoder.matches(password, user.getPassword())) {
            loginAttemptStore.recordFailure(lockKey);
            throw new BusinessException(ResultCode.LOGIN_FAILED);
        }

        loginAttemptStore.clear(lockKey);
        HttpSession existing = request.getSession(false);
        if (existing != null) {
            existing.invalidate();
        }
        HttpSession session = request.getSession(true);
        session.setAttribute(SessionKeys.USER_ID, user.getId());
        session.setAttribute(SessionKeys.ROLE, user.getRole());
        session.setAttribute(SessionKeys.CLUB_ID, user.getClubId());
        return toVo(user);
    }

    @Override
    public void logout(HttpSession session) {
        if (session != null) {
            session.invalidate();
        }
    }

    @Override
    public LoginUserVo currentUser(HttpSession session) {
        Integer userId = requireUserId(session);
        User user = userMapper.selectById(userId);
        if (user == null) {
            session.invalidate();
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        if (!Integer.valueOf(NORMAL_STATUS).equals(user.getStatus())) {
            session.invalidate();
            throw new BusinessException(ResultCode.ACCOUNT_DISABLED);
        }
        // 角色与社团以数据库为准，避免会话中的旧值继续生效
        session.setAttribute(SessionKeys.ROLE, user.getRole());
        session.setAttribute(SessionKeys.CLUB_ID, user.getClubId());
        return toVo(user);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changePassword(HttpSession session, String oldPassword, String newPassword) {
        Integer userId = requireUserId(session);
        User user = userMapper.selectById(userId);
        if (user == null) {
            session.invalidate();
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        if (!passwordEncoder.matches(oldPassword, user.getPassword())) {
            throw new BusinessException(ResultCode.OLD_PASSWORD_ERROR);
        }
        if (newPassword == null || !PASSWORD_PATTERN.matcher(newPassword).matches()) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "新密码需 8-20 位且同时包含字母与数字");
        }
        if (userMapper.updatePassword(userId, passwordEncoder.encode(newPassword)) == 0) {
            session.invalidate();
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
    }

    /**
     * 只从会话读取当前用户 id，杜绝请求参数伪造他人身份。
     */
    private Integer requireUserId(HttpSession session) {
        Object userId = session == null ? null : session.getAttribute(SessionKeys.USER_ID);
        if (!(userId instanceof Integer)) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        return (Integer) userId;
    }

    private LoginUserVo toVo(User user) {
        return new LoginUserVo(user.getId(), user.getAccount(), user.getNickname(),
                user.getRole(), user.getCreditScore(), user.getClubId());
    }

}
