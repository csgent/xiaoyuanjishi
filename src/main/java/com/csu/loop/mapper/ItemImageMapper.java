package com.csu.loop.mapper;

import com.csu.loop.po.ItemImage;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * t_item_image 数据访问。
 */
public interface ItemImageMapper {

    /**
     * 批量写入物品图片，sortNo 按列表顺序从 0 开始。
     */
    int batchInsert(@Param("itemId") Integer itemId, @Param("images") List<String> images);

    /**
     * 按物品查询图片，封面在前。
     */
    List<ItemImage> selectByItemId(@Param("itemId") Integer itemId);

    /**
     * 批量查询多个物品的图片，按物品与排序号排列。
     */
    List<ItemImage> selectByItemIds(@Param("itemIds") List<Integer> itemIds);

    /**
     * 删除物品的全部图片记录。
     */
    int deleteByItemId(@Param("itemId") Integer itemId);
}