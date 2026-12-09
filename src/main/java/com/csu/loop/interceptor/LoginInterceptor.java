package com.csu.loop.interceptor;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.ResultCode;
import com.csu.loop.common.SessionKeys;
import com.csu.loop.security.RequireRole;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.util.List;
import java.util.Set;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.HttpMethod;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.util.UrlPathHelper;

/**
 * 登录与角色拦截器。
 *
 * <p>只回答「能不能进」：没有登录态返回 10001，角色不匹配返回 10002。
 * 具体资源是否归属当前用户由 Service 层判断，这里不做任何数据查询。</p>
 *
 * <p>角色注解优先取方法上的 {@link RequireRole}，方法未标注时取类上的。</p>
 */
public class LoginInterceptor implements HandlerInterceptor {

    /**
     * 无需登录即可访问的路径。
     */
    private static final Set<String> WHITE_LIST = Set.of("/api/auth/login", "/api/health");

    /**
     * 公开接口前缀：捐赠凭证扫码验真不依赖登录态。
     */
    private static final List<String> WHITE_PREFIXES = List.of(
            "/api/donation/credential/", "/api/donations/credential/");

    private final UrlPathHelper pathHelper = new UrlPathHelper();

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // 预检请求不携带会话，直接放行，由后续 CORS 配置响应
        if (HttpMethod.OPTIONS.matches(request.getMethod())) {
            return true;
        }
        String path = pathHelper.getPathWithinApplication(request);
        if (path.length() > 1 && path.endsWith("/")) {
            path = path.substring(0, path.length() - 1);
        }
        if (isWhitelisted(path)) {
            return true;
        }

        HttpSession session = request.getSession(false);
        Object userId = session == null ? null : session.getAttribute(SessionKeys.USER_ID);
        if (!(userId instanceof Integer)) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }

        RequireRole requireRole = AnnotatedElementUtils.findMergedAnnotation(
                handlerMethod.getMethod(), RequireRole.class);
        if (requireRole == null) {
            requireRole = AnnotatedElementUtils.findMergedAnnotation(
                    handlerMethod.getBeanType(), RequireRole.class);
        }
        if (requireRole == null) {
            return true;
        }

        Object role = session.getAttribute(SessionKeys.ROLE);
        for (String allowed : requireRole.value()) {
            if (allowed.equals(role)) {
                return true;
            }
        }
        throw new BusinessException(ResultCode.FORBIDDEN);
    }

    /**
     * 精确匹配白名单，或命中公开接口前缀。
     */
    private boolean isWhitelisted(String path) {
        if (WHITE_LIST.contains(path)) {
            return true;
        }
        for (String prefix : WHITE_PREFIXES) {
            if (path.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }
}