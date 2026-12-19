package com.csu.loop.mapper;

import com.csu.loop.po.Category;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * t_category 数据访问。
 */
public interface CategoryMapper {

    /**
     * 按主键查询分类。
     */
    Category selectById(@Param("id") Integer id);

    /**
     * 按主键批量查询分类。
     */
    List<Category> selectByIds(@Param("ids") List<Integer> ids);

    /**
     * 筛选项字典使用：只返回展示中的分类，按排序号排列。
     */
    List<Category> selectVisible();
}
