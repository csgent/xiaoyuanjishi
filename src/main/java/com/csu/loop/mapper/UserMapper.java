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
     * 更新个人资料中允许修改的字段：昵称、头像、校区、联系方式。
     *
     * <p>传入对象的字段为 null 表示不修改；空字符串表示清空。学号、认证状态、
     * 角色与信用分不在此语句的更新范围内。</p>
     *
     * @return 影响行数
     */
    int updateProfile(User user);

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

    /**
     * 按主键升序锁定同一评价关系中的两名用户，用于串行化同一对用户的评价与计分判断。
     */
    List<Integer> lockUserPair(@Param("firstUserId") Integer firstUserId,
                               @Param("secondUserId") Integer secondUserId);
}
