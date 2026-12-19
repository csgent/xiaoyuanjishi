package com.csu.loop.mapper;

import com.csu.loop.po.DonationAudit;

/**
 * t_donation_audit 数据访问。
 */
public interface DonationAuditMapper {

    /**
     * 写入一条审核事件，audit_time 取数据库当前时间。
     *
     * @return 影响行数
     */
    int insert(DonationAudit audit);
}
