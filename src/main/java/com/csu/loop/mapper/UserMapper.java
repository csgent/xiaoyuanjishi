package com.csu.loop.mapper;

import com.csu.loop.common.PageQuery;
import com.csu.loop.po.User;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * t_user 数据访问。
 */
public interface UserMapper {

    /**
     * 按主键查询。
     */
    User selectById(@Param("id") Integer id);

    /**
     * 按主键批量查询。
     */
    List<User> selectByIds(@Param("ids") List<Integer> ids);

    /**
     * 按登录账号查询。
     */
    User selectByAccount(@Param("account") String account);

    /**
     * 按主键更新密码摘要。
     *
     * @return 影响行数，0 表示记录不存在
     */
    int updatePassword(@Param("id") Integer id, @Param("password") String password);

    /**
     * 条件更新状态，仅当当前状态等于 fromStatus 时更新。
     *
     * @return 影响行数，0 表示状态已变化或记录不存在
     */
    int updateStatus(@Param("id") Integer id,
                     @Param("fromStatus") Integer fromStatus,
                     @Param("toStatus") Integer toStatus);

    /**
     * 分页查询，按主键倒序。
     */
    List<User> selectPage(@Param("query") PageQuery query);

    /**
     * 分页总数。
     */
    long countPage();

    /**
     * 增减诚信积分。
     *
     * @return 影响行数，0 表示记录不存在
     */
    int addCreditScore(@Param("id") Integer id, @Param("delta") int delta);
}