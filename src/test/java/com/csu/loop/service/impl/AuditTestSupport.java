package com.csu.loop.service.impl;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.csu.loop.aspect.OperLogContext;
import com.csu.loop.common.Role;
import com.csu.loop.common.SessionKeys;
import com.csu.loop.common.util.CreditRuleEngine;
import com.csu.loop.mapper.ItemMapper;
import com.csu.loop.mapper.OperLogMapper;
import com.csu.loop.mapper.ReportMapper;
import com.csu.loop.mapper.UserMapper;
import com.csu.loop.po.Item;
import com.csu.loop.po.OperLog;
import com.csu.loop.po.Report;
import com.csu.loop.po.User;
import com.csu.loop.service.CreditService;
import com.csu.loop.service.NotificationService;
import jakarta.servlet.http.HttpSession;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.lang.reflect.InvocationTargetException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.transaction.annotation.Transactional;

/**
 * 管理员审核与举报处置单元测试的内存依赖。
 *
 * <p>只模拟 Mapper 的条件更新结果和调用顺序，不连接数据库；真实事务回滚由
 * {@code scripts/acceptance_admin_audit.ps1} 针对 MySQL 验收。</p>
 */
final class AuditTestSupport {

    private AuditTestSupport() {
    }

    @FunctionalInterface
    private interface Invocation {
        Object invoke(Method method, Object[] args) throws Throwable;
    }

    static final class CreditCall {
        final Integer userId;
        final int changeValue;
        final String ruleCode;
        final String bizNo;
        final String remark;

        CreditCall(Integer userId, int changeValue, String ruleCode, String bizNo, String remark) {
            this.userId = userId;
            this.changeValue = changeValue;
            this.ruleCode = ruleCode;
            this.bizNo = bizNo;
            this.remark = remark;
        }
    }

    static final class NotificationCall {
        final Integer userId;
        final String templateCode;
        final String bizNo;
        final Map<String, String> variables;

        NotificationCall(Integer userId, String templateCode, String bizNo, Map<String, String> variables) {
            this.userId = userId;
            this.templateCode = templateCode;
            this.bizNo = bizNo;
            this.variables = variables;
        }
    }

    /**
     * 一次测试用的内存后端。物品状态和举报状态只有条件匹配时才会更新，
     * 因此可以模拟并发抢占（强制返回 0）以及批量审核中的状态过期。
     */
    static final class Backend {
        final List<String> events = new ArrayList<>();
        final List<CreditCall> credits = new ArrayList<>();
        final List<OperLog> logs = new ArrayList<>();
        final List<NotificationCall> notifications = new ArrayList<>();
        final Map<Integer, Item> items = new LinkedHashMap<>();
        final List<Report> pendingReports = new ArrayList<>();

        final User admin = user(1, "admin", Role.ADMIN);
        final User owner = user(2, "student01", Role.STUDENT);
        final User reporter = user(3, "student02", Role.STUDENT);

        Report report;
        int forcedMarkHandledResult = -1;
        int forcedItemUpdateResult = -1;

        Backend item(Item item) {
            items.put(item.getId(), item);
            return this;
        }

        Backend report(Report report) {
            this.report = report;
            return this;
        }

        Backend pending(Report report) {
            pendingReports.add(report);
            return this;
        }

        Item item(int id) {
            return items.get(id);
        }

        UserMapper userMapper() {
            return proxy(UserMapper.class, (method, args) -> {
                if ("selectById".equals(method.getName())) {
                    Integer id = (Integer) args[0];
                    for (User user : Arrays.asList(admin, owner, reporter)) {
                        if (user != null && user.getId().equals(id)) {
                            return user;
                        }
                    }
                    return null;
                }
                return defaultValue(method);
            });
        }

        ReportMapper reportMapper() {
            return proxy(ReportMapper.class, (method, args) -> {
                if ("selectById".equals(method.getName())) {
                    return findReport((Integer) args[0]);
                }
                if ("selectPendingItemReports".equals(method.getName())) {
                    return new ArrayList<>(pendingReports);
                }
                if ("markHandled".equals(method.getName())) {
                    Integer id = (Integer) args[0];
                    Integer fromStatus = (Integer) args[1];
                    Integer toStatus = (Integer) args[2];
                    String handleUser = (String) args[3];
                    String handleRemark = (String) args[4];
                    LocalDateTime handledAt = (LocalDateTime) args[5];
                    events.add("report:" + id + ":" + fromStatus + "->" + toStatus);
                    if (forcedMarkHandledResult >= 0) {
                        return forcedMarkHandledResult;
                    }
                    Report target = findReport(id);
                    if (target == null || !fromStatus.equals(target.getStatus())) {
                        return 0;
                    }
                    target.setStatus(toStatus);
                    target.setHandleUser(handleUser);
                    target.setHandleRemark(handleRemark);
                    target.setHandledAt(handledAt);
                    return 1;
                }
                return defaultValue(method);
            });
        }

        ItemMapper itemMapper() {
            return proxy(ItemMapper.class, (method, args) -> {
                if ("selectById".equals(method.getName())) {
                    return items.get((Integer) args[0]);
                }
                if ("selectByIdForUpdate".equals(method.getName())) {
                    return items.get((Integer) args[0]);
                }
                if ("countOnSaleByOwner".equals(method.getName())) {
                    Integer ownerId = (Integer) args[0];
                    int count = 0;
                    for (Item item : items.values()) {
                        if (ownerId != null && ownerId.equals(item.getOwnerId())
                                && Integer.valueOf(1).equals(item.getStatus())
                                && !Integer.valueOf(1).equals(item.getIsDeleted())) {
                            count++;
                        }
                    }
                    return count;
                }
                if ("updateStatus".equals(method.getName())) {
                    Integer id = (Integer) args[0];
                    Integer fromStatus = (Integer) args[1];
                    Integer toStatus = (Integer) args[2];
                    events.add("item:" + id + ":" + fromStatus + "->" + toStatus);
                    if (forcedItemUpdateResult >= 0) {
                        return forcedItemUpdateResult;
                    }
                    Item target = items.get(id);
                    if (target == null
                            || Integer.valueOf(1).equals(target.getIsDeleted())
                            || !fromStatus.equals(target.getStatus())) {
                        return 0;
                    }
                    target.setStatus(toStatus);
                    return 1;
                }
                return defaultValue(method);
            });
        }

        OperLogMapper operLogMapper() {
            return proxy(OperLogMapper.class, (method, args) -> {
                if ("insert".equals(method.getName())) {
                    OperLog log = (OperLog) args[0];
                    logs.add(log);
                    events.add("log:" + log.getOperType());
                    return 1;
                }
                return defaultValue(method);
            });
        }

        /**
         * 模拟切面在方法执行期间收集日志：测试代理开启上下文，并在记录时按原顺序写入内存日志。
         */
        void acceptLog(OperLog log) {
            logs.add(log);
            events.add("log:" + log.getOperType());
        }

        CreditService creditService() {
            return (userId, changeValue, ruleCode, bizNo, remark) -> {
                credits.add(new CreditCall(userId, changeValue, ruleCode, bizNo, remark));
                events.add("credit:" + userId + ":" + ruleCode + ":" + bizNo + ":" + changeValue);
            };
        }

        NotificationService notificationService() {
            return (userId, templateCode, bizNo, variables) -> {
                notifications.add(new NotificationCall(userId, templateCode, bizNo, variables));
                events.add("notify:" + userId + ":" + templateCode + ":" + bizNo);
            };
        }

        CreditRuleEngine ruleEngine() {
            return new CreditRuleEngine(null) {
                @Override
                public int delta(String ruleCode) {
                    if ("REPORT_VALID".equals(ruleCode)) {
                        return -15;
                    }
                    throw new IllegalArgumentException("unexpected rule: " + ruleCode);
                }
            };
        }

        private Report findReport(Integer id) {
            if (report != null && report.getId().equals(id)) {
                return report;
            }
            for (Report candidate : pendingReports) {
                if (candidate.getId().equals(id)) {
                    return candidate;
                }
            }
            return null;
        }
    }

    static User user(int id, String account, String role) {
        User user = new User();
        user.setId(id);
        user.setAccount(account);
        user.setRole(role);
        user.setCreditScore(85);
        return user;
    }

    static Item item(int id, int ownerId, String title, int status) {
        Item item = new Item();
        item.setId(id);
        item.setOwnerId(ownerId);
        item.setTitle(title);
        item.setStatus(status);
        item.setIsDeleted(0);
        return item;
    }

    static Report report(int id, int reporterId, String targetType, int targetId, int status) {
        Report report = new Report();
        report.setId(id);
        report.setReporterId(reporterId);
        report.setTargetType(targetType);
        report.setTargetId(targetId);
        report.setReason("用户举报");
        report.setStatus(status);
        return report;
    }

    static HttpSession session(Integer userId) {
        return (HttpSession) Proxy.newProxyInstance(
                HttpSession.class.getClassLoader(),
                new Class<?>[]{HttpSession.class},
                (proxy, method, args) -> {
                    if ("getAttribute".equals(method.getName())) {
                        return SessionKeys.USER_ID.equals(args[0]) ? userId : null;
                    }
                    if ("toString".equals(method.getName())) {
                        return "AuditTestHttpSession";
                    }
                    return defaultValue(method);
                });
    }

    /**
     * 旧单元测试直接构造 ServiceImpl，没有 Spring AOP 代理；用该代理开启切面上下文，
     * 使日志采集与生产路径一致（日志仅由 {@code OperLogContext.record} 产生，调用失败时丢弃）。
     */
    static <T> T logged(Class<T> serviceType, T target, Backend backend) {
        return serviceType.cast(Proxy.newProxyInstance(
                serviceType.getClassLoader(),
                new Class<?>[]{serviceType},
                (proxy, method, args) -> {
                    if (Object.class.equals(method.getDeclaringClass())) {
                        if ("toString".equals(method.getName())) {
                            return serviceType.getSimpleName() + "LoggedProxy";
                        }
                        if ("hashCode".equals(method.getName())) {
                            return System.identityHashCode(proxy);
                        }
                        if ("equals".equals(method.getName())) {
                            return proxy == args[0];
                        }
                    }
                    int eventMark = backend.events.size();
                    int logMark = backend.logs.size();
                    OperLogContext.Frame frame =
                            OperLogContext.begin(backend.admin, null, backend::acceptLog);
                    boolean success = false;
                    try {
                        Object result = method.invoke(target,
                                args == null ? new Object[0] : args);
                        success = true;
                        return result;
                    } catch (InvocationTargetException e) {
                        throw e.getCause();
                    } finally {
                        OperLogContext.end(frame);
                        if (!success) {
                            while (backend.logs.size() > logMark) {
                                backend.logs.remove(backend.logs.size() - 1);
                            }
                            for (int i = backend.events.size() - 1; i >= eventMark; i--) {
                                if (backend.events.get(i).startsWith("log:")) {
                                    backend.events.remove(i);
                                }
                            }
                        }
                    }
                }));
    }

    static void assertTransactional(Class<?> type, String methodName, Class<?>... parameterTypes) throws Exception {
        Transactional transaction = type.getMethod(methodName, parameterTypes)
                .getAnnotation(Transactional.class);
        assertNotNull(methodName + " 必须标注 @Transactional", transaction);
        assertTrue(methodName + " 必须设置 rollbackFor = Exception.class",
                Arrays.asList(transaction.rollbackFor()).contains(Exception.class));
    }

    private static <T> T proxy(Class<T> type, Invocation invocation) {
        return type.cast(Proxy.newProxyInstance(
                type.getClassLoader(),
                new Class<?>[]{type},
                (proxy, method, args) -> {
                    if (Object.class.equals(method.getDeclaringClass())) {
                        if ("toString".equals(method.getName())) {
                            return type.getSimpleName() + "Proxy";
                        }
                        if ("hashCode".equals(method.getName())) {
                            return System.identityHashCode(proxy);
                        }
                        if ("equals".equals(method.getName())) {
                            return proxy == args[0];
                        }
                    }
                    return invocation.invoke(method, args);
                }));
    }

    private static Object defaultValue(Method method) {
        Class<?> type = method.getReturnType();
        if (type == int.class) {
            return 0;
        }
        if (type == long.class) {
            return 0L;
        }
        if (type == boolean.class) {
            return false;
        }
        return null;
    }
}
