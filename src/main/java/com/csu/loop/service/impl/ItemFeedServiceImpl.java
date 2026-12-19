package com.csu.loop.service.impl;

import com.csu.loop.common.PageQuery;
import com.csu.loop.common.PageResult;
import com.csu.loop.mapper.CategoryMapper;
import com.csu.loop.mapper.ItemImageMapper;
import com.csu.loop.mapper.ItemMapper;
import com.csu.loop.po.Category;
import com.csu.loop.po.ItemImage;
import com.csu.loop.service.ItemFeedService;
import com.csu.loop.vo.CategoryChipVO;
import com.csu.loop.vo.ItemCardVO;
import com.csu.loop.vo.ItemFeedRowVO;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 首页与集市卡片数据：全部来自数据库中的在售物品，不再使用演示数据。
 */
@Service
public class ItemFeedServiceImpl implements ItemFeedService {

    private static final String ALL = "all";
    private static final String MODE_EXCHANGE = "exchange";
    private static final String MODE_CONSIGN = "consign";
    private static final String MODE_CHARITY = "charity";
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final ItemMapper itemMapper;
    private final ItemImageMapper itemImageMapper;
    private final CategoryMapper categoryMapper;

    public ItemFeedServiceImpl(ItemMapper itemMapper, ItemImageMapper itemImageMapper,
                               CategoryMapper categoryMapper) {
        this.itemMapper = itemMapper;
        this.itemImageMapper = itemImageMapper;
        this.categoryMapper = categoryMapper;
    }

    @Override
    public PageResult<ItemCardVO> list(PageQuery query, String mode, Integer categoryId) {
        PageQuery pageQuery = query == null ? new PageQuery() : query;
        String tradeMode = normalizeTradeMode(mode);
        if (MODE_CHARITY.equals(tradeMode)) {
            // 当前数据库没有公益流转模式，不伪造列表。
            return new PageResult<>(0, pageQuery.getPageNum(), pageQuery.getPageSize(), new ArrayList<>());
        }
        long total = itemMapper.countFeed(tradeMode, categoryId);
        if (total <= 0) {
            return new PageResult<>(0, pageQuery.getPageNum(), pageQuery.getPageSize(), new ArrayList<>());
        }
        List<ItemFeedRowVO> rows = itemMapper.selectFeed(tradeMode, categoryId,
                pageQuery.getOffset(), pageQuery.getPageSize());
        fillCoverUrl(rows);
        List<ItemCardVO> cards = new ArrayList<>(rows.size());
        for (ItemFeedRowVO row : rows) {
            cards.add(toCard(row));
        }
        return new PageResult<>(total, pageQuery.getPageNum(), pageQuery.getPageSize(), cards);
    }

    @Override
    public List<CategoryChipVO> categories() {
        Map<Integer, Integer> countMap = new HashMap<>();
        for (CategoryChipVO chip : itemMapper.countOnSaleByCategory()) {
            if (chip.getId() != null) {
                countMap.put(chip.getId(), chip.getCount());
            }
        }
        List<Category> visible = categoryMapper.selectVisible();
        Map<Integer, List<Category>> children = new HashMap<>();
        List<Category> roots = new ArrayList<>();
        for (Category category : visible) {
            if (category.getParentId() == null || category.getParentId() == 0) {
                roots.add(category);
            } else {
                children.computeIfAbsent(category.getParentId(), key -> new ArrayList<>()).add(category);
            }
        }

        List<CategoryChipVO> chips = new ArrayList<>();
        chips.add(new CategoryChipVO(0, "全部", "✨", (int) itemMapper.countOnSaleTotal()));
        for (Category root : roots) {
            int count = countMap.getOrDefault(root.getId(), 0);
            for (Category child : children.getOrDefault(root.getId(), Collections.emptyList())) {
                count += countMap.getOrDefault(child.getId(), 0);
            }
            chips.add(new CategoryChipVO(root.getId(), root.getCategoryName(), iconFor(root.getCategoryName()), count));
        }
        return chips;
    }

    private void fillCoverUrl(List<ItemFeedRowVO> rows) {
        List<Integer> missingIds = new ArrayList<>();
        for (ItemFeedRowVO row : rows) {
            if (isBlank(row.getCoverUrl())) {
                missingIds.add(row.getId());
            }
        }
        if (missingIds.isEmpty()) {
            return;
        }
        Map<Integer, String> firstImage = new HashMap<>();
        for (ItemImage image : itemImageMapper.selectByItemIds(missingIds)) {
            if (image.getItemId() != null && !firstImage.containsKey(image.getItemId())) {
                firstImage.put(image.getItemId(), image.getImgUrl());
            }
        }
        for (ItemFeedRowVO row : rows) {
            if (isBlank(row.getCoverUrl())) {
                row.setCoverUrl(firstImage.get(row.getId()));
            }
        }
    }

    private ItemCardVO toCard(ItemFeedRowVO row) {
        ItemCardVO card = new ItemCardVO();
        card.setId(row.getId());
        card.setTitle(row.getTitle());
        card.setCoverUrl(row.getCoverUrl());
        card.setConditionLevel(formatCondition(row.getConditionLevel()));
        card.setCampus(row.getCampus());
        card.setCategoryId(row.getCategoryId());
        card.setCategoryName(row.getCategoryName());
        card.setOwnerName(row.getOwnerName());
        card.setOwnerInitial(initialOf(row.getOwnerName()));
        card.setTimeLabel(row.getCreatedAt() == null ? "" : row.getCreatedAt().format(TIME_FORMAT));

        String tradeMode = row.getTradeMode() == null
                ? MODE_EXCHANGE : row.getTradeMode().trim().toLowerCase(Locale.ROOT);
        if (MODE_CONSIGN.equals(tradeMode)) {
            card.setModeKey("consign");
            card.setModeLabel("寄售");
            card.setPriceLabel("¥ " + formatPrice(row.getPrice()));
            card.setPriceNote("");
            card.setPriceClass("");
        } else if (MODE_CHARITY.equals(tradeMode)) {
            card.setModeKey("charity");
            card.setModeLabel("公益");
            card.setPriceLabel("免费");
            card.setPriceNote("公益捐赠");
            card.setPriceClass("price--free");
        } else {
            card.setModeKey("swap");
            card.setModeLabel("交换");
            card.setPriceLabel("以物换物");
            card.setPriceNote("");
            card.setPriceClass("price--swap");
        }
        return card;
    }

    private String iconFor(String categoryName) {
        if (categoryName == null) {
            return "🏷️";
        }
        return switch (categoryName.trim()) {
            case "教材书籍" -> "📚";
            case "数码电子" -> "🎧";
            case "生活用品" -> "🧺";
            case "服饰鞋包" -> "👕";
            case "运动户外" -> "🏸";
            case "美妆个护" -> "💄";
            case "乐器文娱" -> "🎸";
            case "宿舍家具" -> "🪑";
            case "自行车/出行" -> "🚲";
            case "票券卡类" -> "🎫";
            case "手工艺品" -> "🧶";
            case "其他闲置" -> "📦";
            default -> "🏷️";
        };
    }

    private String normalizeTradeMode(String mode) {
        if (mode == null || isBlank(mode)) {
            return null;
        }
        String normalized = mode.trim().toLowerCase(Locale.ROOT);
        if (ALL.equals(normalized)) {
            return null;
        }
        if ("swap".equals(normalized)) {
            return MODE_EXCHANGE;
        }
        if (MODE_EXCHANGE.equals(normalized) || MODE_CONSIGN.equals(normalized)
                || MODE_CHARITY.equals(normalized)) {
            return normalized;
        }
        return null;
    }

    private String formatCondition(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return "";
        }
        String value = raw.trim();
        try {
            int level = Integer.parseInt(value);
            if (level == 10) {
                return "全新";
            }
            if (level >= 1 && level <= 9) {
                return level + "成新";
            }
        } catch (NumberFormatException ignore) {
            // 已经存成「9成新」「全新」等文案时原样返回。
        }
        return value;
    }

    private String formatPrice(BigDecimal price) {
        BigDecimal value = price == null ? BigDecimal.ZERO : price.setScale(2, RoundingMode.HALF_UP);
        return new DecimalFormat("#,##0.00").format(value);
    }

    private String initialOf(String name) {
        if (name == null || name.trim().isEmpty()) {
            return "同";
        }
        return name.trim().substring(0, 1);
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
