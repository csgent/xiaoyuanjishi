package com.csu.loop.common.util;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.ResultCode;
import com.csu.loop.mapper.DonationMapper;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import org.springframework.stereotype.Component;

/**
 * 捐赠凭证号生成器（P-02-07）。
 *
 * <p>规则：CSU + yyyyMM + 6 位当月流水，按月重置。流水从 t_donation 当月最大
 * 凭证号递增；并发下由 uk_credential_no 唯一索引兜底，调用方捕获
 * DuplicateKeyException 后重试一次，二次失败返回 60001。</p>
 */
@Component
public class CredentialNoGenerator {

    private static final DateTimeFormatter MONTH_FORMAT = DateTimeFormatter.ofPattern("yyyyMM");
    private static final String PREFIX = "CSU";
    private static final int SEQ_WIDTH = 6;
    private static final int MAX_SEQ = 999999;

    private final DonationMapper donationMapper;

    public CredentialNoGenerator(DonationMapper donationMapper) {
        this.donationMapper = donationMapper;
    }

    /**
     * 生成下一个凭证号：CSU + yyyyMM + 6 位流水。
     */
    public String next() {
        String prefix = PREFIX + YearMonth.now().format(MONTH_FORMAT);
        String latest = donationMapper.selectLatestCredentialNo(prefix);
        int sequence = 1;
        if (latest != null) {
            if (latest.length() != prefix.length() + SEQ_WIDTH) {
                throw new BusinessException(ResultCode.SYSTEM_ERROR, "凭证号格式异常");
            }
            try {
                sequence = Integer.parseInt(latest.substring(prefix.length())) + 1;
            } catch (NumberFormatException exception) {
                throw new BusinessException(ResultCode.SYSTEM_ERROR, "凭证号格式异常");
            }
        }
        if (sequence > MAX_SEQ) {
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "当月凭证号已用尽");
        }
        return prefix + String.format("%0" + SEQ_WIDTH + "d", sequence);
    }
}