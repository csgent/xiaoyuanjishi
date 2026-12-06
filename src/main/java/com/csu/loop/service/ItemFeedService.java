package com.csu.loop.service;

import com.csu.loop.common.PageQuery;
import com.csu.loop.common.PageResult;
import com.csu.loop.vo.CategoryChipVO;
import com.csu.loop.vo.ItemCardVO;
import java.util.List;

/**
 * 首页与集市卡片数据。当前为演示数据，后续替换为 ItemService 查询。
 */
public interface ItemFeedService {

    PageResult<ItemCardVO> list(PageQuery query, String mode, Integer categoryId, boolean empty);

    List<CategoryChipVO> categories();
}