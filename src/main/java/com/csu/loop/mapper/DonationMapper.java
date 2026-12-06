package com.csu.loop.mapper;

import com.csu.loop.po.Donation;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * t_donation 数据访问。
 */
public interface DonationMapper {

    /**
     * 新增捐赠申请，回填主键。
     */
    int insert(Donation donation);

    /**
     * 按主键查询。
     */
    Donation selectById(@Param("id") Integer id);

    /**
     * 按凭证号查询。
     */
    Donation selectByCredentialNo(@Param("credentialNo") String credentialNo);

    /**
     * 社团维度分页查询，按主键倒序。
     */
    List<Donation> selectByClubAndStatus(@Param("clubId") Integer clubId,
                                         @Param("status") Integer status,
                                         @Param("offset") long offset,
                                         @Param("pageSize") int pageSize);

    /**
     * 社团维度总数。
     */
    long countByClubAndStatus(@Param("clubId") Integer clubId,
                              @Param("status") Integer status);

    /**
     * 审核通过：仅待审核申请可更新，同时写入用途与凭证号。
     *
     * @return 影响行数，0 表示状态已变化或记录不存在
     */
    int approve(@Param("id") Integer id,
                @Param("purpose") String purpose,
                @Param("credentialNo") String credentialNo);

    /**
     * 审核驳回：仅待审核申请可更新，同时写入驳回原因。
     *
     * @return 影响行数，0 表示状态已变化或记录不存在
     */
    int reject(@Param("id") Integer id,
               @Param("rejectReason") String rejectReason);

    /**
     * 查询指定前缀下最大的凭证号并加锁，用于生成当月流水号。
     */
    String selectLatestCredentialNo(@Param("prefix") String prefix);
}
