package com.csu.loop.aspect;

import com.csu.loop.po.OperLog;
import com.csu.loop.po.User;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;

/**
 * 当前被切面拦截的方法上下文。
 *
 * <p>业务方法内用 {@link #record(User, String, String)} 提供准确的业务操作人、类型和描述；
 * 切面只在方法成功返回后读取这些记录并投递到异步写入队列。这里不做任何数据库写入，
 * 且所有服务方法内的记录调用都不能向外抛异常。</p>
 */
public final class OperLogContext {

    private static final ThreadLocal<Deque<Frame>> FRAMES =
            ThreadLocal.withInitial(ArrayDeque::new);

    private OperLogContext() {
    }

    public static Frame begin(User operator, String clientIp) {
        return begin(operator, clientIp, null);
    }

    /**
     * @param listener 仅用于测试观察成功提交的日志；生产切面不传
     */
    public static Frame begin(User operator, String clientIp, Consumer<OperLog> listener) {
        Frame frame = new Frame(operator, clientIp, listener);
        FRAMES.get().push(frame);
        return frame;
    }

    /**
     * 结束当前上下文并返回本次收集到的日志快照。
     */
    public static List<OperLog> end(Frame frame) {
        if (frame == null) {
            return Collections.emptyList();
        }
        Deque<Frame> frames = FRAMES.get();
        frames.removeFirstOccurrence(frame);
        if (frames.isEmpty()) {
            FRAMES.remove();
        }
        return frame.snapshot();
    }

    /**
     * 在服务方法内记录一条操作日志。没有切面上下文时直接忽略。
     */
    public static void record(User operator, String operType, String operDesc) {
        Frame frame = FRAMES.get().peek();
        if (frame == null) {
            return;
        }
        try {
            frame.add(operator, operType, operDesc);
        } catch (Throwable ignored) {
            // 日志采集失败不得影响主业务。
        }
    }

    public static final class Frame {

        private final User operator;
        private final String clientIp;
        private final Consumer<OperLog> listener;
        private final List<OperLog> logs = new ArrayList<>();

        private Frame(User operator, String clientIp, Consumer<OperLog> listener) {
            this.operator = operator;
            this.clientIp = clientIp;
            this.listener = listener;
        }

        private void add(User actor, String operType, String operDesc) {
            User effectiveActor = actor == null ? operator : actor;
            OperLog log = new OperLog();
            if (effectiveActor != null) {
                log.setUserId(effectiveActor.getId());
                log.setUserName(effectiveActor.getAccount());
                log.setRole(effectiveActor.getRole());
            }
            log.setOperType(operType);
            log.setOperDesc(operDesc);
            log.setClientIp(clientIp);
            log.setCreatedAt(LocalDateTime.now());
            OperLogSanitizer.sanitize(log,
                    effectiveActor == null ? null : effectiveActor.getStudentNo());
            if (listener != null) {
                try {
                    listener.accept(log);
                } catch (Throwable ignored) {
                    // 观察者失败同样不能影响主业务。
                }
            }
            logs.add(log);
        }

        private List<OperLog> snapshot() {
            return new ArrayList<>(logs);
        }
    }
}
