package com.csu.loop.common.util;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.cache.RedisKeyBuilder;
import com.csu.loop.mapper.CreditLogMapper;
import com.csu.loop.mapper.DonationMapper;
import com.csu.loop.mapper.OrderMapper;
import com.csu.loop.po.CreditLog;
import org.junit.Test;

import java.lang.reflect.Proxy;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * P-02-07 公共方法库的单元测试：编号生成、核销码、二维码、脱敏、JSON 与 Redis 键。
 */
public class CommonUtilsTest {

    @Test
    public void orderNoGeneratorIncrementsDailySequence() {
        String prefix = "EX" + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        OrderMapper mapper = proxy(OrderMapper.class, (method, args) -> {
            if ("selectLatestOrderNo".equals(method)) {
                return prefix + "0009";
            }
            return null;
        });
        OrderNoGenerator generator = new OrderNoGenerator(mapper);
        assertEquals(prefix + "0010", generator.nextExchange());
    }

    @Test
    public void credentialNoGeneratorStartsAndIncrements() {
        String prefix = "CSU" + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMM"));
        DonationMapper empty = proxy(DonationMapper.class, (method, args) -> null);
        assertEquals(prefix + "000001", new CredentialNoGenerator(empty).next());

        DonationMapper mapper = proxy(DonationMapper.class, (method, args) -> {
            if ("selectLatestCredentialNo".equals(method)) {
                return prefix + "000123";
            }
            return null;
        });
        assertEquals(prefix + "000124", new CredentialNoGenerator(mapper).next());
    }

    @Test
    public void verifyCodeIsEightDigits() {
        for (int i = 0; i < 50; i++) {
            String code = VerifyCodeGenerator.next();
            assertEquals(8, code.length());
            assertTrue(code.chars().allMatch(Character::isDigit));
        }
    }

    @Test
    public void qrCodePngHasPngSignature() {
        byte[] png = QrCodeUtil.png(QrCodeUtil.payload(42L, "20261209"), 240);
        assertNotNull(png);
        assertTrue(png.length > 200);
        assertEquals((byte) 0x89, png[0]);
        assertEquals((byte) 0x50, png[1]);
        assertEquals((byte) 0x4E, png[2]);
        assertEquals((byte) 0x47, png[3]);
        assertEquals("LOOP-APPT:42:20261209", QrCodeUtil.payload(42L, "20261209"));
    }

    @Test
    public void maskKeepsHeadAndTail() {
        assertEquals("2023**01", MaskUtil.account("20231201"));
        assertEquals("138****5678", MaskUtil.phone("13812345678"));
    }

    @Test
    public void jsonUsesConfiguredPatterns() {
        SampleJson sample = new SampleJson();
        sample.setTime(LocalDateTime.of(2026, 12, 9, 18, 0, 0));
        String json = JsonUtil.toJson(sample);
        assertTrue(json.contains("2026-12-09 18:00:00"));
        SampleJson parsed = JsonUtil.parse(json, SampleJson.class);
        assertEquals(sample.getTime(), parsed.getTime());
    }

    @Test
    public void redisKeysFollowDesign() {
        assertEquals("loop:tag:user:7", RedisKeyBuilder.userTag(7));
        assertEquals("loop:hot:南校区", RedisKeyBuilder.hot("南校区"));
        assertEquals("loop:activity:quota:3", RedisKeyBuilder.quota(3));
        assertEquals("loop:item:view:9", RedisKeyBuilder.itemView(9));
    }

    @Test
    public void creditRuleEngineReadsDictionary() {
        List<CreditLog> dict = new ArrayList<>();
        CreditLog finish = new CreditLog();
        finish.setRuleCode("FINISH");
        finish.setChangeValue(5);
        dict.add(finish);
        CreditLogMapper mapper = proxy(CreditLogMapper.class, (method, args) -> {
            if ("selectRuleDict".equals(method)) {
                return dict;
            }
            return null;
        });
        CreditRuleEngine engine = new CreditRuleEngine(mapper);
        engine.afterPropertiesSet();
        assertEquals(5, engine.delta("FINISH"));
        assertEquals(1, engine.ruleCount());
        try {
            engine.delta("NOT_EXIST");
            fail("规则缺失必须抛异常");
        } catch (BusinessException expected) {
            assertNotNull(expected.getMessage());
        }
    }

    /** 测试用 JSON 载体。 */
    public static class SampleJson {

        private LocalDateTime time;

        public LocalDateTime getTime() {
            return time;
        }

        public void setTime(LocalDateTime time) {
            this.time = time;
        }
    }

    private static <T> T proxy(Class<T> type, Handler handler) {
        Object instance = Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type},
                (proxy, method, args) -> handler.invoke(method.getName(), args));
        return type.cast(instance);
    }

    @FunctionalInterface
    private interface Handler {
        Object invoke(String method, Object[] args) throws Exception;
    }
}