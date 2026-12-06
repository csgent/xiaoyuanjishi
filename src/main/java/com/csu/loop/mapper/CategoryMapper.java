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
}