package com.csu.loop.aspect;

import com.csu.loop.mapper.OperLogMapper;
import com.csu.loop.po.OperLog;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 操作日志异步写入器：有界内存队列 + 独立守护线程批量落库。
 *
 * <p>{@link #enqueue(OperLog)} 永不向外抛异常。写入器未运行（尚未启动或已停止）或队列已满时
 * 丢弃并累加 {@link #getDroppedCount()}；批量写入失败只累加失败计数，不重试、不影响主业务。</p>
 */
@Component
public class OperLogWriter implements InitializingBean, DisposableBean {

    static final int DEFAULT_QUEUE_CAPACITY = 4096;
    static final int DEFAULT_BATCH_SIZE = 100;
    static final long DEFAULT_POLL_TIMEOUT_MILLIS = 100L;

    private static final Log LOG = LogFactory.getLog(OperLogWriter.class);

    private final OperLogMapper operLogMapper;
    private final BlockingQueue<OperLog> queue;
    private final int batchSize;
    private final long pollTimeoutMillis;
    private final AtomicLong droppedCount = new AtomicLong();
    private final AtomicLong writtenCount = new AtomicLong();
    private final AtomicLong failedCount = new AtomicLong();
    private final AtomicBoolean running = new AtomicBoolean(false);

    private volatile Thread worker;

    @Autowired
    public OperLogWriter(OperLogMapper operLogMapper) {
        this(operLogMapper, DEFAULT_QUEUE_CAPACITY, DEFAULT_BATCH_SIZE,
                DEFAULT_POLL_TIMEOUT_MILLIS);
    }

    OperLogWriter(OperLogMapper operLogMapper, int queueCapacity, int batchSize,
                  long pollTimeoutMillis) {
        if (queueCapacity < 1 || batchSize < 1 || pollTimeoutMillis < 1) {
            throw new IllegalArgumentException("非法操作日志队列参数");
        }
        this.operLogMapper = operLogMapper;
        this.queue = new ArrayBlockingQueue<>(queueCapacity);
        this.batchSize = batchSize;
        this.pollTimeoutMillis = pollTimeoutMillis;
    }

    @Override
    public void afterPropertiesSet() {
        start();
    }

    @Override
    public void destroy() {
        stop();
    }

    public synchronized void start() {
        if (!running.compareAndSet(false, true)) {
            return;
        }
        Thread thread = new Thread(this::runLoop, "oper-log-writer");
        thread.setDaemon(true);
        worker = thread;
        thread.start();
    }

    public synchronized void stop() {
        if (!running.getAndSet(false)) {
            return;
        }
        Thread thread = worker;
        if (thread != null) {
            thread.interrupt();
            try {
                thread.join(3000L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    /**
     * 入队前先脱敏；写入器未运行、队列已满或任何异常都只计数并返回 false，
     * 调用方可以据此发现日志没有真正进入队列。
     */
    public boolean enqueue(OperLog log) {
        if (log == null) {
            return false;
        }
        try {
            OperLogSanitizer.sanitize(log);
            if (!running.get()) {
                droppedCount.incrementAndGet();
                return false;
            }
            if (queue.offer(log)) {
                return true;
            }
            droppedCount.incrementAndGet();
            return false;
        } catch (Throwable ignored) {
            droppedCount.incrementAndGet();
            return false;
        }
    }

    public long getDroppedCount() {
        return droppedCount.get();
    }

    public long getWrittenCount() {
        return writtenCount.get();
    }

    public long getFailedCount() {
        return failedCount.get();
    }

    public int getQueueSize() {
        return queue.size();
    }

    private void runLoop() {
        while (running.get()) {
            try {
                OperLog first = queue.poll(pollTimeoutMillis, TimeUnit.MILLISECONDS);
                if (first == null) {
                    continue;
                }
                List<OperLog> batch = new ArrayList<>(batchSize);
                batch.add(first);
                queue.drainTo(batch, batchSize - 1);
                writeBatch(batch);
            } catch (InterruptedException e) {
                if (!running.get()) {
                    break;
                }
            } catch (Throwable error) {
                LOG.warn("操作日志异步线程异常", error);
            }
        }
        drainOnShutdown();
    }

    private void drainOnShutdown() {
        while (true) {
            List<OperLog> batch = new ArrayList<>(batchSize);
            OperLog first = queue.poll();
            if (first == null) {
                return;
            }
            batch.add(first);
            queue.drainTo(batch, batchSize - 1);
            writeBatch(batch);
        }
    }

    private void writeBatch(List<OperLog> batch) {
        if (batch == null || batch.isEmpty()) {
            return;
        }
        try {
            operLogMapper.batchInsert(batch);
            writtenCount.addAndGet(batch.size());
        } catch (Throwable error) {
            failedCount.addAndGet(batch.size());
            LOG.warn("操作日志批量写入失败，本轮丢弃 " + batch.size() + " 条", error);
        }
    }
}
