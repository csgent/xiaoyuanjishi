package com.csu.loop.aspect;

import com.csu.loop.aspect.annotation.OperLog;
import com.csu.loop.common.SessionKeys;
import com.csu.loop.mapper.UserMapper;
import com.csu.loop.po.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.aop.support.AopUtils;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * 拦截标注 {@link OperLog} 的方法：采集操作人、角色、类型、描述、IP 与时间，
 * 成功返回后投递到异步写入队列。耗时和结果不采集、不落库。
 */
@Aspect
@Component
public class OperLogAspect {

    private final OperLogWriter writer;
    private final UserMapper userMapper;

    public OperLogAspect(OperLogWriter writer, UserMapper userMapper) {
        this.writer = writer;
        this.userMapper = userMapper;
    }

    @Around("@annotation(com.csu.loop.aspect.annotation.OperLog)")
    public Object around(ProceedingJoinPoint joinPoint) throws Throwable {
        Method method = resolveMethod(joinPoint);
        OperLog annotation = findAnnotation(joinPoint, method);
        User operator = null;
        String clientIp = null;
        try {
            operator = resolveOperator(joinPoint.getArgs());
            clientIp = resolveClientIp();
        } catch (Throwable ignored) {
            // 操作人/客户端信息采集失败不能阻断业务方法执行。
        }

        OperLogContext.Frame frame = OperLogContext.begin(operator, clientIp);
        boolean success = false;
        try {
            Object result = joinPoint.proceed();
            success = true;
            return result;
        } finally {
            List<com.csu.loop.po.OperLog> logs = OperLogContext.end(frame);
            if (success) {
                try {
                    publish(logs, annotation, method, operator, clientIp);
                } catch (Throwable ignored) {
                    // 日志入队或事务回调注册失败不得影响主业务。
                }
            }
        }
    }

    private void publish(List<com.csu.loop.po.OperLog> logs, OperLog annotation,
                         Method method, User operator, String clientIp) {
        final List<com.csu.loop.po.OperLog> toWrite = new ArrayList<>();
        if (logs == null || logs.isEmpty()) {
            toWrite.add(fallbackLog(annotation, method, operator, clientIp));
        } else {
            toWrite.addAll(logs);
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    enqueueAll(toWrite);
                }
            });
        } else {
            enqueueAll(toWrite);
        }
    }

    private void enqueueAll(List<com.csu.loop.po.OperLog> logs) {
        for (com.csu.loop.po.OperLog log : logs) {
            try {
                writer.enqueue(log);
            } catch (Throwable ignored) {
                // 单条失败不影响其他日志，更不影响主业务。
            }
        }
    }

    private com.csu.loop.po.OperLog fallbackLog(OperLog annotation, Method method,
                                                User operator, String clientIp) {
        com.csu.loop.po.OperLog log = new com.csu.loop.po.OperLog();
        if (operator != null) {
            log.setUserId(operator.getId());
            log.setUserName(operator.getAccount());
            log.setRole(operator.getRole());
        }
        String type = annotation == null ? null : annotation.operType();
        if (isBlank(type)) {
            type = method.getName().toUpperCase(Locale.ROOT);
        }
        String desc = annotation == null ? null : annotation.operDesc();
        if (isBlank(desc)) {
            desc = method.getName();
        }
        log.setOperType(type);
        log.setOperDesc(desc);
        log.setClientIp(clientIp);
        log.setCreatedAt(LocalDateTime.now());
        OperLogSanitizer.sanitize(log, operator == null ? null : operator.getStudentNo());
        return log;
    }

    private Method resolveMethod(ProceedingJoinPoint joinPoint) {
        Method method = ((MethodSignature) joinPoint.getSignature()).getMethod();
        Object target = joinPoint.getTarget();
        if (target != null) {
            Method specific = AopUtils.getMostSpecificMethod(method, target.getClass());
            if (specific != null) {
                return specific;
            }
        }
        return method;
    }

    private OperLog findAnnotation(ProceedingJoinPoint joinPoint, Method method) {
        OperLog annotation = AnnotatedElementUtils.findMergedAnnotation(method, OperLog.class);
        if (annotation != null) {
            return annotation;
        }
        Method original = ((MethodSignature) joinPoint.getSignature()).getMethod();
        return AnnotatedElementUtils.findMergedAnnotation(original, OperLog.class);
    }

    private User resolveOperator(Object[] args) {
        if (args == null) {
            return null;
        }
        for (Object arg : args) {
            if (arg instanceof HttpSession) {
                Object userId = ((HttpSession) arg).getAttribute(SessionKeys.USER_ID);
                if (userId instanceof Integer) {
                    return userMapper.selectById((Integer) userId);
                }
            }
        }
        for (Object arg : args) {
            if (arg instanceof User) {
                return (User) arg;
            }
        }
        return null;
    }

    private String resolveClientIp() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (attributes instanceof ServletRequestAttributes) {
            HttpServletRequest request = ((ServletRequestAttributes) attributes).getRequest();
            if (request != null) {
                return request.getRemoteAddr();
            }
        }
        return null;
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
