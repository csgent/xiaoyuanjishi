package com.csu.loop.aspect;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import com.csu.loop.dto.OperLogQuery;
import com.csu.loop.mapper.OperLogMapper;
import com.csu.loop.po.OperLog;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;

public class OperLogWriterTest {

    @Test
    public void independentWorkerWritesSanitizedLogsInBatches() throws Exception {
        StubMapper mapper = new StubMapper();
        OperLogWriter writer = new OperLogWriter(mapper, 16, 10, 10L);
        OperLog first = log("学生20210001");
        OperLog second = log("学生20210002");
        OperLog third = log("学生20210003");
        writer.start();
        try {
            assertTrue(writer.enqueue(first));
            assertTrue(writer.enqueue(second));
            assertTrue(writer.enqueue(third));
            waitUntil(() -> writer.getWrittenCount() == 3L);
            assertTrue(mapper.batches.get() >= 1);
            assertEquals(3, mapper.inserted.size());
            assertNotEquals(Thread.currentThread().getName(), mapper.batchThreadName);
            assertEquals("oper-log-writer", mapper.batchThreadName);
            assertEquals("学生2021**01", mapper.inserted.get(0).getOperDesc());
            assertEquals(3L, writer.getWrittenCount());
            assertEquals(0L, writer.getDroppedCount());
            assertEquals(0, writer.getQueueSize());
        } finally {
            writer.stop();
        }
    }

    @Test
    public void enqueueBeforeStartIsRejectedAndCounted() {
        OperLogWriter writer = new OperLogWriter(new StubMapper(), 2, 10, 10L);
        assertFalse(writer.enqueue(log("one")));
        assertFalse(writer.enqueue(null));

        assertEquals(1L, writer.getDroppedCount());
        assertEquals(0, writer.getQueueSize());
        assertEquals(0L, writer.getWrittenCount());
    }

    @Test
    public void enqueueAfterStopIsRejectedAndCounted() {
        OperLogWriter writer = new OperLogWriter(new StubMapper(), 2, 10, 10L);
        writer.start();
        writer.stop();

        assertFalse(writer.enqueue(log("late")));

        assertEquals(1L, writer.getDroppedCount());
        assertEquals(0, writer.getQueueSize());
    }

    @Test
    public void failedBatchIsCountedAndWorkerContinues() throws Exception {
        StubMapper mapper = new StubMapper();
        mapper.failOnce = true;
        OperLogWriter writer = new OperLogWriter(mapper, 16, 10, 10L);
        writer.start();
        try {
            assertTrue(writer.enqueue(log("first")));
            waitUntil(() -> writer.getFailedCount() == 1L);
            assertEquals(0L, writer.getWrittenCount());
            assertEquals(0, mapper.inserted.size());

            assertTrue(writer.enqueue(log("second")));
            waitUntil(() -> writer.getWrittenCount() == 1L);
            assertEquals(1L, writer.getFailedCount());
            assertEquals(1, mapper.inserted.size());
        } finally {
            writer.stop();
        }
    }

    private static OperLog log(String description) {
        OperLog log = new OperLog();
        log.setUserId(7);
        log.setUserName("20210001");
        log.setRole("admin");
        log.setOperType("ITEM_AUDIT");
        log.setOperDesc(description);
        log.setClientIp("10.20.30.40");
        return log;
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

    private static class StubMapper implements OperLogMapper {
        private final List<OperLog> inserted = new ArrayList<>();
        private final AtomicInteger batches = new AtomicInteger();
        private volatile CountDownLatch latch = new CountDownLatch(1);
        private volatile String batchThreadName;
        private volatile boolean failOnce;

        @Override
        public synchronized int insert(OperLog log) {
            inserted.add(log);
            return 1;
        }

        @Override
        public synchronized int batchInsert(List<OperLog> logs) {
            batchThreadName = Thread.currentThread().getName();
            batches.incrementAndGet();
            if (failOnce) {
                failOnce = false;
                latch.countDown();
                throw new IllegalStateException("database unavailable");
            }
            inserted.addAll(logs);
            latch.countDown();
            return logs.size();
        }

        @Override
        public long countByQuery(OperLogQuery query) {
            return 0;
        }

        @Override
        public List<OperLog> selectPageByQuery(OperLogQuery query) {
            return new ArrayList<>();
        }

        @Override
        public List<OperLog> selectAllByQuery(OperLogQuery query) {
            return new ArrayList<>();
        }
    }
}
