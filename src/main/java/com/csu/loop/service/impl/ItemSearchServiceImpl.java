package com.csu.loop.service.impl;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.CreditLevel;
import com.csu.loop.common.EmptyReason;
import com.csu.loop.common.PageQuery;
import com.csu.loop.common.ResultCode;
import com.csu.loop.dto.ItemSearchCondition;
import com.csu.loop.dto.ItemSearchQuery;
import com.csu.loop.mapper.CategoryMapper;
import com.csu.loop.mapper.ItemImageMapper;
import com.csu.loop.mapper.ItemMapper;
import com.csu.loop.po.Category;
import com.csu.loop.po.ItemImage;
import com.csu.loop.service.ItemSearchService;
import com.csu.loop.vo.ItemFilterCategoryVO;
import com.csu.loop.vo.ItemFilterOptionVO;
import com.csu.loop.vo.ItemFilterOptionsVO;
import com.csu.loop.vo.ItemFilterPriceRangeVO;
import com.csu.loop.vo.ItemSearchItemVO;
import com.csu.loop.vo.ItemSearchResultVO;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 物品检索实现。
 *
 * <p>排序只在内部常量之间选择，XML 使用 choose 输出固定的 ORDER BY 片段，任何原始入参
 * 都不会进入 SQL。关键词长度校验、LIKE 转义与空结果归因都在本层完成。</p>
 */
@Service
public class ItemSearchServiceImpl implements ItemSearchService {

    static final int MAX_KEYWORD_LENGTH = 50;
    private static final String LIKE_ESCAPE = "!";
    private static final String SORT_CREATED_AT_DESC = "CREATED_AT_DESC";
    private static final String SORT_PRICE_ASC = "PRICE_ASC";
    private static final String SORT_CREDIT_DESC = "CREDIT_DESC";

    private final ItemMapper itemMapper;
    private final ItemImageMapper itemImageMapper;
    private final CategoryMapper categoryMapper;

    public ItemSearchServiceImpl(ItemMapper itemMapper,
                                 ItemImageMapper itemImageMapper,
                                 CategoryMapper categoryMapper) {
        this.itemMapper = itemMapper;
        this.itemImageMapper = itemImageMapper;
        this.categoryMapper = categoryMapper;
    }

    @Override
    public ItemSearchResultVO search(ItemSearchQuery query) {
        ItemSearchQuery raw = query == null ? new ItemSearchQuery() : query;
        PageQuery page = new PageQuery(raw.getPageNum(), raw.getPageSize());
        ItemSearchCondition condition = new ItemSearchCondition();
        condition.setKeywordPattern(toKeywordPattern(raw.getKeyword()));
        condition.setCategoryId(raw.getCategoryId());
        condition.setConditionLevel(trimToNull(raw.getConditionLevel()));
        condition.setMinPrice(raw.getMinPrice());
        condition.setMaxPrice(raw.getMaxPrice());
        condition.setCampus(trimToNull(raw.getCampus()));
        condition.setSortKey(normalizeSort(raw.getSort()));
        condition.setOffset(page.getOffset());
        condition.setPageSize(page.getPageSize());

        long total = itemMapper.countSearchItems(condition);
        if (total <= 0) {
            EmptyReason reason = EmptyReason.NO_MATCH;
            if (hasRefinements(condition) && itemMapper.countOnSaleByKeyword(condition) > 0) {
                reason = EmptyReason.FILTER_TOO_STRICT;
            }
            return new ItemSearchResultVO(0, page.getPageNum(), page.getPageSize(),
                    new ArrayList<>(), reason);
        }

        List<ItemSearchItemVO> items = itemMapper.selectSearchItems(condition);
        if (items == null) {
            items = new ArrayList<>();
        }
        fillCoverAndCredit(items);
        return new ItemSearchResultVO(total, page.getPageNum(), page.getPageSize(), items, null);
    }

    @Override
    public ItemFilterOptionsVO filterOptions() {
        ItemFilterOptionsVO result = new ItemFilterOptionsVO();
        result.setKeywordMaxLength(MAX_KEYWORD_LENGTH);
        result.setMaxPageSize(PageQuery.MAX_PAGE_SIZE);

        List<ItemFilterCategoryVO> categories = new ArrayList<>();
        List<Category> categoryRows = categoryMapper.selectVisible();
        if (categoryRows != null) {
            for (Category category : categoryRows) {
                categories.add(new ItemFilterCategoryVO(
                        category.getId(), category.getParentId(), category.getCategoryName()));
            }
        }
        result.setCategories(categories);

        List<ItemFilterOptionVO> conditions = new ArrayList<>();
        for (int level = 10; level >= 1; level--) {
            conditions.add(new ItemFilterOptionVO(String.valueOf(level),
                    level == 10 ? "全新" : level + "成新"));
        }
        result.setConditions(conditions);

        List<String> campuses = itemMapper.selectOnSaleCampuses();
        result.setCampuses(campuses == null ? new ArrayList<>() : campuses);

        List<ItemFilterPriceRangeVO> ranges = new ArrayList<>();
        ranges.add(priceRange("0.00", "50.00", "50元及以下"));
        ranges.add(priceRange("50.01", "100.00", "50.01-100元"));
        ranges.add(priceRange("100.01", "300.00", "100.01-300元"));
        ranges.add(priceRange("300.01", "1000.00", "300.01-1000元"));
        ranges.add(priceRange("1000.01", null, "1000元以上"));
        result.setPriceRanges(ranges);
        return result;
    }

    private ItemFilterPriceRangeVO priceRange(String min, String max, String label) {
        return new ItemFilterPriceRangeVO(
                min == null ? null : new BigDecimal(min),
                max == null ? null : new BigDecimal(max),
                label);
    }

    /**
     * 去除首尾空白后校验长度，并把 %、_、! 转成以 ! 为 ESCAPE 的字面量。
     */
    static String toKeywordPattern(String raw) {
        String keyword = trimToNull(raw);
        if (keyword == null) {
            return null;
        }
        if (keyword.codePointCount(0, keyword.length()) > MAX_KEYWORD_LENGTH) {
            throw new BusinessException(ResultCode.PARAM_ERROR,
                    "关键词不能超过 " + MAX_KEYWORD_LENGTH + " 个字符");
        }
        String escaped = keyword
                .replace(LIKE_ESCAPE, LIKE_ESCAPE + LIKE_ESCAPE)
                .replace("%", LIKE_ESCAPE + "%")
                .replace("_", LIKE_ESCAPE + "_");
        return "%" + escaped + "%";
    }

    /**
     * 白名单之外的任何排序值都安静回落到默认的发布时间倒序。
     */
    static String normalizeSort(String raw) {
        String value = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        if ("price asc".equals(value) || "price_asc".equals(value)) {
            return SORT_PRICE_ASC;
        }
        if ("credit desc".equals(value) || "credit_desc".equals(value)) {
            return SORT_CREDIT_DESC;
        }
        return SORT_CREATED_AT_DESC;
    }

    private boolean hasRefinements(ItemSearchCondition condition) {
        return condition.getCategoryId() != null
                || condition.getConditionLevel() != null
                || condition.getMinPrice() != null
                || condition.getMaxPrice() != null
                || condition.getCampus() != null;
    }

    private void fillCoverAndCredit(List<ItemSearchItemVO> items) {
        if (items.isEmpty()) {
            return;
        }
        List<Integer> ids = new ArrayList<>(items.size());
        for (ItemSearchItemVO item : items) {
            ids.add(item.getId());
        }
        Map<Integer, String> covers = new HashMap<>();
        List<ItemImage> images = itemImageMapper.selectByItemIds(ids);
        if (images != null) {
            for (ItemImage image : images) {
                covers.putIfAbsent(image.getItemId(), image.getImgUrl());
            }
        }
        for (ItemSearchItemVO item : items) {
            item.setCoverUrl(covers.get(item.getId()));
            item.setOwnerCreditLevel(
                    CreditLevel.fromScore(item.getOwnerCreditScore()).getLabel());
        }
    }

    private static String trimToNull(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim();
        return value.isEmpty() ? null : value;
    }
}
