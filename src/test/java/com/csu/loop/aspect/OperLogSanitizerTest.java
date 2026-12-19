package com.csu.loop.aspect;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.csu.loop.po.OperLog;
import org.junit.Test;

public class OperLogSanitizerTest {

    @Test
    public void masksStudentNumbersAndPhonesAndTrimsFields() {
        OperLog log = new OperLog();
        log.setUserName("  20210001  ");
        log.setRole("  admin  ");
        log.setOperType("  ITEM_AUDIT  ");
        log.setOperDesc("学号20210001，手机13800138000，编号12345678，特殊S2021ABC。");
        log.setClientIp("  10.20.30.40  ");

        OperLogSanitizer.sanitize(log, "S2021ABC");

        assertEquals("2021**01", log.getUserName());
        assertEquals("admin", log.getRole());
        assertEquals("ITEM_AUDIT", log.getOperType());
        assertEquals("学号2021**01，手机138****8000，编号1234**78，特殊S202**BC。",
                log.getOperDesc());
        assertEquals("10.20.30.40", log.getClientIp());
    }

    @Test
    public void limitsEveryStringColumnAndKeepsNulls() {
        OperLog log = new OperLog();
        log.setUserName(repeat('u', 80));
        log.setRole(repeat('r', 80));
        log.setOperType(repeat('t', 80));
        log.setOperDesc(repeat('d', 300));
        log.setClientIp(repeat('i', 80));

        OperLogSanitizer.sanitize(log);

        assertEquals(OperLogSanitizer.USER_NAME_MAX_LENGTH, log.getUserName().length());
        assertEquals(OperLogSanitizer.ROLE_MAX_LENGTH, log.getRole().length());
        assertEquals(OperLogSanitizer.OPER_TYPE_MAX_LENGTH, log.getOperType().length());
        assertEquals(OperLogSanitizer.OPER_DESC_MAX_LENGTH, log.getOperDesc().length());
        assertEquals(OperLogSanitizer.CLIENT_IP_MAX_LENGTH, log.getClientIp().length());

        OperLog empty = new OperLog();
        empty.setOperType("   ");
        OperLogSanitizer.sanitize(empty);
        assertNull(empty.getOperType());
        assertNull(empty.getOperDesc());
    }

    private static String repeat(char value, int count) {
        StringBuilder builder = new StringBuilder(count);
        for (int i = 0; i < count; i++) {
            builder.append(value);
        }
        return builder.toString();
    }
}
