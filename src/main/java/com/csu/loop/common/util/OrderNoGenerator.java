package com.csu.loop.common.util;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.ResultCode;
import com.csu.loop.mapper.OrderMapper;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import org.springframework.stereotype.Component;

/**
 * 流转单号生成器（P-02-07 / C6）。
 *
 * <p>单号规则：EX/CS + yyyyMMdd + 当日流水。流水基于数据库当日最大单号递增，
 * 不做进程内计数；并发下由 t_order.order_no 唯一索引兜底，调用方捕获
 * DuplicateKeyException 后重试。历史数据为 6 位流水时沿用 6 位宽度，避免取号中断。</p>
 */
@Component
public class OrderNoGenerator {

    private static final DateTimeFormatter DAY_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final String EXCHANGE_PREFIX = "EX";
    private static final String CONSIGN_PREFIX = "CS";
    private static final int MIN_SEQ_WIDTH = 4;

    private final OrderMapper orderMapper;

    public OrderNoGenerator(OrderMapper orderMapper) {
        this.orderMapper = orderMapper;
    }

    /**
     * 交换单号：EX + yyyyMMdd + 4 位当日流水。
     */
    public String nextExchange() {
        return next(EXCHANGE_PREFIX);
    }

    /**
     * 寄售单号：CS + yyyyMMdd + 4 位当日流水。
     */
    public String nextConsign() {
        return next(CONSIGN_PREFIX);
    }

    private String next(String modePrefix) {
        String prefix = modePrefix + LocalDate.now().format(DAY_FORMAT);
        String latest = orderMapper.selectLatestOrderNo(prefix);
        int sequence = 1;
        int width = MIN_SEQ_WIDTH;
        if (latest != null) {
            String tail = latest.substring(prefix.length());
            if (!tail.chars().allMatch(Character::isDigit) || tail.isEmpty()) {
                throw new BusinessException(ResultCode.SYSTEM_ERROR, "流转单号格式异常");
            }
            width = Math.max(MIN_SEQ_WIDTH, tail.length());
            try {
                sequence = Integer.parseInt(tail) + 1;
            } catch (NumberFormatException exception) {
                throw new BusinessException(ResultCode.SYSTEM_ERROR, "流转单号格式异常");
            }
        }
        String tail = String.format("%0" + width + "d", sequence);
        if (tail.length() > width) {
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "当日流转单号已用尽");
        }
        return prefix + tail;
    }
}