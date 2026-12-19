package com.csu.loop.mapper;

import com.csu.loop.po.Skill;
import java.util.List;
import org.apache.ibatis.annotations.Param;

/**
 * t_skill 数据访问。
 *
 * <p>匹配度不入库：大厅分页在 SQL 内用当前用户的标签集合实时计算排序分
 * （双向 2、单向 1、无 0），先按分数降序，同分按发布时间倒序。</p>
 */
public interface SkillMapper {

    /**
     * 新增技能，回填自增主键。
     */
    int insert(Skill skill);

    /**
     * 按主键查询。
     */
    Skill selectById(@Param("id") Integer id);

    /**
     * 查询某用户全部有效技能。
     */
    List<Skill> selectActiveByUser(@Param("userId") Integer userId);

    /**
     * 按用户分页查询本人的全部技能记录（含已关闭），按主键倒序。
     */
    List<Skill> selectByUserId(@Param("userId") Integer userId,
                               @Param("offset") long offset,
                               @Param("pageSize") int pageSize);

    /**
     * 用户本人的技能记录总数（含已关闭）。
     */
    long countByUserId(@Param("userId") Integer userId);

    /**
     * 技能大厅分页：排除自己，按实时匹配度降序、发布时间倒序。
     *
     * @param myOfferTags 当前用户可提供标签并集，可为空列表
     * @param myNeedTags  当前用户期望标签并集，可为空列表
     */
    List<Skill> selectHallPage(@Param("excludeUserId") Integer excludeUserId,
                               @Param("myOfferTags") List<String> myOfferTags,
                               @Param("myNeedTags") List<String> myNeedTags,
                               @Param("offset") int offset,
                               @Param("pageSize") int pageSize);

    /**
     * 技能大厅总数（排除自己）。
     */
    long countHall(@Param("excludeUserId") Integer excludeUserId);
}
