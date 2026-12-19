package com.csu.loop.service;

import com.csu.loop.dto.ItemSearchQuery;
import com.csu.loop.vo.ItemFilterOptionsVO;
import com.csu.loop.vo.ItemSearchResultVO;

/**
 * API-31 在售物品检索与 API-32 筛选项字典。
 */
public interface ItemSearchService {

    /**
     * 关键词匹配标题或描述，其余条件取交集；只查在售且未删除的物品。
     */
    ItemSearchResultVO search(ItemSearchQuery query);

    /**
     * 返回分类、成色、校区与价格区间的可用筛选项。
     */
    ItemFilterOptionsVO filterOptions();
}
