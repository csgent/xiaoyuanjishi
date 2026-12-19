package com.csu.loop.aspect;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.csu.loop.aspect.annotation.OperLog;
import com.csu.loop.common.Role;
import com.csu.loop.common.SessionKeys;
import com.csu.loop.dto.OperLogQuery;
import com.csu.loop.mapper.OperLogMapper;
import com.csu.loop.mapper.UserMapper;
import com.csu.loop.po.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.After;
import org.junit.Test;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

public class OperLogAspectTest {

    @After
    public void clearRequest() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    public void aspectRecordsOperatorRoleTypeDescriptionAndClientIp() throws Exception {
        StubMapper mapper = new StubMapper();
        OperLogWriter writer = new OperLogWriter(mapper, 32, 10, 10L);
        writer.start();
        try {
            AuditTarget proxy = proxy(new OperLogAspect(writer, userMapper()), new AuditTarget());
            HttpSession session = session(7);
            RequestContextHolder.setRequestAttributes(requestAttributes("10.20.30.40"));

            assertEquals("audited", proxy.audited(session));
            assertTrue(mapper.latch.await(3, TimeUnit.SECONDS));
            assertEquals(1, mapper.inserted.size());
            com.csu.loop.po.OperLog log = mapper.inserted.get(0);
            assertEquals(Integer.valueOf(7), log.getUserId());
            assertEquals("2021**01", log.getUserName());
            assertEquals(Role.ADMIN, log.getRole());
            assertEquals("ITEM_AUDIT", log.getOperType());
            assertEquals("物品审核 学号2021**01", log.getOperDesc());
            assertEquals("10.20.30.40", log.getClientIp());
            assertNotNull(log.getCreatedAt());

            // 方法没有显式 record 时，以注解配置兜底生成一条日志。
            assertEquals("fallback", proxy.fallback(session));
            waitUntil(() -> mapper.inserted.size() == 2);
            com.csu.loop.po.OperLog fallback = mapper.inserted.get(1);
            assertEquals("FALLBACK_TYPE", fallback.getOperType());
            assertEquals("兜底描述", fallback.getOperDesc());
            assertEquals("10.20.30.40", fallback.getClientIp());
            assertEquals(Role.ADMIN, fallback.getRole());
        } finally {
            writer.stop();
        }
    }

    @Test
    public void failedBusinessMethodDoesNotPublishLog() throws Exception {
        StubMapper mapper = new StubMapper();
        OperLogWriter writer = new OperLogWriter(mapper, 32, 10, 10L);
        writer.start();
        try {
            AuditTarget proxy = proxy(new OperLogAspect(writer, userMapper()), new AuditTarget());
            IllegalStateException error = assertThrows(IllegalStateException.class,
                    () -> proxy.failing(session(7)));
            assertEquals("business failure", error.getMessage());
            Thread.sleep(50L);
            assertEquals(0, mapper.inserted.size());
        } finally {
            writer.stop();
        }
    }

    @Test
    public void queueFailureNeverBreaksBusinessMethod() {
        OperLogWriter throwingWriter = new OperLogWriter(null, 1, 1, 1L) {
            @Override
            public boolean enqueue(com.csu.loop.po.OperLog log) {
                throw new IllegalStateException("queue failure");
            }
        };
        AuditTarget proxy = proxy(new OperLogAspect(throwingWriter, userMapper()),
                new AuditTarget());
        assertEquals("audited", proxy.audited(session(7)));
    }

    private static AuditTarget proxy(OperLogAspect aspect, AuditTarget target) {
        AspectJProxyFactory factory = new AspectJProxyFactory(target);
        factory.setProxyTargetClass(true);
        factory.addAspect(aspect);
        return factory.getProxy();
    }

    private static UserMapper userMapper() {
        User user = new User();
        user.setId(7);
        user.setAccount("20210001");
        user.setStudentNo("20210001");
        user.setRole(Role.ADMIN);
        return (UserMapper) Proxy.newProxyInstance(
                OperLogAspectTest.class.getClassLoader(),
                new Class<?>[]{UserMapper.class},
                (proxy, method, args) -> "selectById".equals(method.getName()) ? user : null);
    }

    private static HttpSession session(int userId) {
        return (HttpSession) Proxy.newProxyInstance(
                OperLogAspectTest.class.getClassLoader(),
                new Class<?>[]{HttpSession.class},
                (proxy, method, args) -> {
                    if ("getAttribute".equals(method.getName())) {
                        return SessionKeys.USER_ID.equals(args[0]) ? userId : null;
                    }
                    return defaultValue(method.getReturnType());
                });
    }

    private static ServletRequestAttributes requestAttributes(String remoteAddress) {
        HttpServletRequest request = (HttpServletRequest) Proxy.newProxyInstance(
                OperLogAspectTest.class.getClassLoader(),
                new Class<?>[]{HttpServletRequest.class},
                (proxy, method, args) -> {
                    if ("getRemoteAddr".equals(method.getName())) {
                        return remoteAddress;
                    }
                    return defaultValue(method.getReturnType());
                });
        return new ServletRequestAttributes(request);
    }

    private static Object defaultValue(Class<?> type) {
        if (!type.isPrimitive()) {
            return null;
        }
        if (type == boolean.class) {
            return false;
        }
        if (type == int.class) {
            return 0;
        }
        if (type == long.class) {
            return 0L;
        }
        if (type == double.class) {
            return 0d;
        }
        if (type == float.class) {
            return 0f;
        }
        if (type == short.class) {
            return (short) 0;
        }
        if (type == byte.class) {
            return (byte) 0;
        }
        if (type == char.class) {
            return '\0';
        }
        return null;
    }

    private static void waitUntil(Check condition) throws Exception {
        long deadline = System.currentTimeMillis() + 3000L;
        while (!condition.ok() && System.currentTimeMillis() < deadline) {
            Thread.sleep(10L);
        }
        assertTrue(condition.ok());
    }

    private interface Check {
        boolean ok();
    }

    public static class AuditTarget {

        @OperLog(operType = "ITEM_AUDIT", operDesc = "物品审核")
        public String audited(HttpSession session) {
            OperLogContext.record(null, "ITEM_AUDIT", "物品审核 学号20210001");
            return "audited";
        }

        @OperLog(operType = "FALLBACK_TYPE", operDesc = "兜底描述")
        public String fallback(HttpSession session) {
            return "fallback";
        }

        @OperLog(operType = "ITEM_AUDIT", operDesc = "物品审核")
        public String failing(HttpSession session) {
            OperLogContext.record(null, "ITEM_AUDIT", "不应提交");
            throw new IllegalStateException("business failure");
        }
    }

    private static class StubMapper implements OperLogMapper {
        private final List<com.csu.loop.po.OperLog> inserted = new ArrayList<>();
        private volatile CountDownLatch latch = new CountDownLatch(1);

        @Override
        public int insert(com.csu.loop.po.OperLog log) {
            return 0;
        }

        @Override
        public synchronized int batchInsert(List<com.csu.loop.po.OperLog> logs) {
            inserted.addAll(logs);
            latch.countDown();
            return logs.size();
        }

        @Override
        public long countByQuery(OperLogQuery query) {
            return 0;
        }

        @Override
        public List<com.csu.loop.po.OperLog> selectPageByQuery(OperLogQuery query) {
            return new ArrayList<>();
        }

        @Override
        public List<com.csu.loop.po.OperLog> selectAllByQuery(OperLogQuery query) {
            return new ArrayList<>();
        }
    }
}
