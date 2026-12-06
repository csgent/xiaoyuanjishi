package com.csu.loop.service.impl;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.ItemStatus;
import com.csu.loop.common.PageQuery;
import com.csu.loop.common.PageResult;
import com.csu.loop.common.ResultCode;
import com.csu.loop.common.SessionKeys;
import com.csu.loop.common.TradeMode;
import com.csu.loop.dto.ItemRequest;
import com.csu.loop.mapper.CategoryMapper;
import com.csu.loop.mapper.ItemImageMapper;
import com.csu.loop.mapper.ItemMapper;
import com.csu.loop.mapper.OrderMapper;
import com.csu.loop.mapper.UserMapper;
import com.csu.loop.po.Category;
import com.csu.loop.po.Item;
import com.csu.loop.po.ItemImage;
import com.csu.loop.po.User;
import com.csu.loop.service.ItemService;
import com.csu.loop.vo.ItemDetailVO;
import com.csu.loop.vo.MyItemVO;
import jakarta.servlet.http.HttpSession;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 物品服务实现。
 *
 * <p>状态只取 0—4；发布后固定为 0，必须由管理员审核后才变为 1。图片地址只写入
 * t_item_image，t_item 不保存图片字符串。金额一律使用 BigDecimal。</p>
 */
@Service
public class ItemServiceImpl implements ItemService {

    private static final int TITLE_MIN_LENGTH = 4;
    private static final int TITLE_MAX_LENGTH = 60;
    private static final int CONDITION_MIN = 1;
    private static final int CONDITION_MAX = 10;
    private static final int MIN_CREDIT_SCORE = 60;
    private static final int MAX_ON_SALE_COUNT = 10;
    private static final int MAX_IMAGE_COUNT = 6;
    private static final int EXPECT_ITEM_MAX_LENGTH = 100;
    private static final int CAMPUS_MAX_LENGTH = 30;
    private static final int TRADE_PLACE_MAX_LENGTH = 50;
    private static final int DESCRIPTION_MAX_LENGTH = 1000;
    private static final int IMAGE_URL_MAX_LENGTH = 255;
    private static final BigDecimal MAX_PRICE = new BigDecimal("99999999.99");
    private static final BigDecimal MIN_PRICE = new BigDecimal("0.01");
    private static final int MY_PAGE_SIZE = 12;
    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final ItemMapper itemMapper;
    private final ItemImageMapper itemImageMapper;
    private final CategoryMapper categoryMapper;
    private final UserMapper userMapper;
    private final OrderMapper orderMapper;

    public ItemServiceImpl(ItemMapper itemMapper,
                           ItemImageMapper itemImageMapper,
                           CategoryMapper categoryMapper,
                           UserMapper userMapper,
                           OrderMapper orderMapper) {
        this.itemMapper = itemMapper;
        this.itemImageMapper = itemImageMapper;
        this.categoryMapper = categoryMapper;
        this.userMapper = userMapper;
        this.orderMapper = orderMapper;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Integer publish(HttpSession session, ItemRequest request) {
        Integer userId = requireUserId(session);
        if (request == null) {
            throw param("请求体不能为空");
        }
        String title = requireTitle(request.getTitle());
        String conditionLevel = requireCondition(request.getConditionLevel());
        String tradeMode = requireTradeMode(request.getTradeMode());
        BigDecimal price = normalizePrice(tradeMode, request.getPrice());
        String expectItem = normalizeExpectItem(tradeMode, request.getExpectItem());
        String campus = limitLength(request.getCampus(), CAMPUS_MAX_LENGTH, "校区");
        String tradePlace = limitLength(request.getTradePlace(), TRADE_PLACE_MAX_LENGTH, "面交地点");
        String description = limitLength(request.getDescription(), DESCRIPTION_MAX_LENGTH, "描述");
        List<String> images = normalizeImages(request.getImages());
        Integer categoryId = requireCategory(request.getCategoryId());

        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        if (user.getCreditScore() != null && user.getCreditScore() < MIN_CREDIT_SCORE) {
            throw new BusinessException(ResultCode.ITEM_LOCKED, "信用分不足60，暂不能发布物品");
        }
        if (itemMapper.countOnSaleByOwner(userId) >= MAX_ON_SALE_COUNT) {
            throw new BusinessException(ResultCode.ITEM_PUBLISH_LIMIT);
        }

        Item item = new Item();
        item.setOwnerId(userId);
        item.setTitle(title);
        item.setCategoryId(categoryId);
        item.setConditionLevel(conditionLevel);
        item.setTradeMode(tradeMode);
        item.setExpectItem(expectItem);
        item.setPrice(price);
        item.setCampus(campus);
        item.setTradePlace(tradePlace);
        item.setDescription(description);
        item.setStatus(ItemStatus.PENDING);
        item.setViewCount(0);
        item.setIsDeleted(0);
        itemMapper.insert(item);
        if (item.getId() == null) {
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "物品创建失败");
        }
        saveImages(item.getId(), images);
        return item.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HttpSession session, Integer itemId, ItemRequest request) {
        Integer userId = requireUserId(session);
        Item existing = requireOwnedItem(userId, itemId);
        if (request == null) {
            throw param("请求体不能为空");
        }
        if (Integer.valueOf(ItemStatus.LOCKED).equals(existing.getStatus())) {
            throw new BusinessException(ResultCode.ITEM_STATUS_INVALID,
                    "物品已锁定，不允许编辑");
        }

        Item patch = new Item();
        patch.setId(existing.getId());
        patch.setOwnerId(existing.getOwnerId());

        if (request.getTitle() != null) {
            patch.setTitle(requireTitle(request.getTitle()));
        }
        Integer categoryId = existing.getCategoryId();
        if (request.getCategoryId() != null) {
            categoryId = requireCategory(request.getCategoryId());
            patch.setCategoryId(categoryId);
        }
        if (request.getConditionLevel() != null) {
            patch.setConditionLevel(requireCondition(request.getConditionLevel()));
        }
        String tradeMode = existing.getTradeMode();
        if (request.getTradeMode() != null) {
            tradeMode = requireTradeMode(request.getTradeMode());
            patch.setTradeMode(tradeMode);
        }
        if (request.getExpectItem() != null || TradeMode.EXCHANGE.equals(tradeMode)) {
            String rawExpectItem = request.getExpectItem();
            String expectItem = normalizeExpectItem(tradeMode, rawExpectItem == null
                    ? existing.getExpectItem() : rawExpectItem);
            if (rawExpectItem != null && rawExpectItem.trim().isEmpty()
                    && !TradeMode.EXCHANGE.equals(tradeMode)) {
                // 显式清空：写空串而不是 null，避免 MyBatis 动态 SQL 跳过该字段
                patch.setExpectItem("");
            } else if (!sameText(expectItem, existing.getExpectItem())) {
                patch.setExpectItem(expectItem);
            }
        }
        if (request.getPrice() != null || TradeMode.EXCHANGE.equals(tradeMode)) {
            BigDecimal price = normalizePrice(tradeMode, request.getPrice() == null
                    ? existing.getPrice() : request.getPrice());
            if (existing.getPrice() == null || price.compareTo(existing.getPrice()) != 0) {
                patch.setPrice(price);
            }
        }
        if (request.getCampus() != null) {
            patch.setCampus(limitLength(request.getCampus(), CAMPUS_MAX_LENGTH, "校区"));
        }
        if (request.getTradePlace() != null) {
            patch.setTradePlace(limitLength(request.getTradePlace(), TRADE_PLACE_MAX_LENGTH, "面交地点"));
        }
        if (request.getDescription() != null) {
            patch.setDescription(limitLength(request.getDescription(), DESCRIPTION_MAX_LENGTH, "描述"));
        }

        if (itemMapper.updateByIdAndOwner(patch) == 0) {
            throw new BusinessException(ResultCode.ITEM_NOT_FOUND);
        }
        if (request.getImages() != null) {
            List<String> images = normalizeImages(request.getImages());
            itemImageMapper.deleteByItemId(itemId);
            saveImages(itemId, images);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(HttpSession session, Integer itemId, Integer targetStatus) {
        Integer userId = requireUserId(session);
        Item item = requireOwnedItem(userId, itemId);
        if (targetStatus == null || (!Integer.valueOf(ItemStatus.ON_SALE).equals(targetStatus)
                && !Integer.valueOf(ItemStatus.OFF_SHELF).equals(targetStatus))) {
            throw param("目标状态只能为 1（上架）或 3（下架）");
        }
        Integer current = item.getStatus();
        if (Integer.valueOf(ItemStatus.LOCKED).equals(current)) {
            throw new BusinessException(ResultCode.ITEM_STATUS_INVALID, "物品已锁定，不能上下架");
        }
        if (targetStatus.equals(current)) {
            return;
        }
        if (Integer.valueOf(ItemStatus.ON_SALE).equals(targetStatus)
                && !Integer.valueOf(ItemStatus.OFF_SHELF).equals(current)) {
            throw new BusinessException(ResultCode.ITEM_STATUS_INVALID, "只有已下架的物品可以重新上架");
        }
        if (Integer.valueOf(ItemStatus.OFF_SHELF).equals(targetStatus)
                && !Integer.valueOf(ItemStatus.PENDING).equals(current)
                && !Integer.valueOf(ItemStatus.ON_SALE).equals(current)) {
            throw new BusinessException(ResultCode.ITEM_STATUS_INVALID, "当前状态不能下架");
        }
        if (itemMapper.updateStatusByOwner(itemId, userId, current, targetStatus) == 0) {
            throw new BusinessException(ResultCode.ITEM_STATUS_INVALID, "物品状态已变化，请刷新后重试");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(HttpSession session, Integer itemId) {
        Integer userId = requireUserId(session);
        Item item = requireOwnedItem(userId, itemId);
        if (orderMapper.countOngoingByItemId(item.getId()) > 0) {
            throw new BusinessException(ResultCode.ITEM_STATUS_INVALID, "物品存在进行中的流转单，暂不能删除");
        }
        if (itemMapper.markDeleted(itemId, userId) == 0) {
            throw new BusinessException(ResultCode.ITEM_NOT_FOUND);
        }
    }

    @Override
    public PageResult<MyItemVO> listMine(HttpSession session, Integer status, PageQuery query) {
        Integer userId = requireUserId(session);
        if (status != null && !ItemStatus.isValid(status)) {
            throw param("状态只能取 0-4");
        }
        PageQuery safeQuery = new PageQuery(
                query == null ? PageQuery.DEFAULT_PAGE_NUM : query.getPageNum(), MY_PAGE_SIZE);
        long total = itemMapper.countByOwnerAndStatus(userId, status);
        if (total == 0) {
            return new PageResult<>(0, safeQuery.getPageNum(), MY_PAGE_SIZE, new ArrayList<>());
        }
        List<Item> items = itemMapper.selectByOwnerAndStatus(
                userId, status, safeQuery.getOffset(), MY_PAGE_SIZE);
        if (items == null || items.isEmpty()) {
            return new PageResult<>(total, safeQuery.getPageNum(), MY_PAGE_SIZE, new ArrayList<>());
        }
        Map<Integer, List<String>> imageMap = groupImages(items);
        Map<Integer, String> categoryNames = loadCategoryNames(items);
        List<MyItemVO> list = new ArrayList<>(items.size());
        for (Item item : items) {
            list.add(toMyItem(item, imageMap, categoryNames));
        }
        return new PageResult<>(total, safeQuery.getPageNum(), MY_PAGE_SIZE, list);
    }

    @Override
    public PageResult<MyItemVO> listPending(PageQuery query) {
        PageQuery safeQuery = new PageQuery(
                query == null ? PageQuery.DEFAULT_PAGE_NUM : query.getPageNum(), MY_PAGE_SIZE);
        long total = itemMapper.countByStatus(ItemStatus.PENDING);
        if (total == 0) {
            return new PageResult<>(0, safeQuery.getPageNum(), MY_PAGE_SIZE, new ArrayList<>());
        }
        List<Item> items = itemMapper.selectByStatus(
                ItemStatus.PENDING, safeQuery.getOffset(), MY_PAGE_SIZE);
        if (items == null || items.isEmpty()) {
            return new PageResult<>(total, safeQuery.getPageNum(), MY_PAGE_SIZE, new ArrayList<>());
        }
        Map<Integer, List<String>> imageMap = groupImages(items);
        Map<Integer, String> categoryNames = loadCategoryNames(items);
        List<MyItemVO> list = new ArrayList<>(items.size());
        for (Item item : items) {
            list.add(toMyItem(item, imageMap, categoryNames));
        }
        return new PageResult<>(total, safeQuery.getPageNum(), MY_PAGE_SIZE, list);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void audit(Integer itemId, Boolean approved) {
        if (itemId == null || approved == null) {
            throw param("物品编号和审核结果不能为空");
        }
        Item item = itemMapper.selectById(itemId);
        if (item == null || Integer.valueOf(1).equals(item.getIsDeleted())
                || Integer.valueOf(ItemStatus.DELETED).equals(item.getStatus())) {
            throw new BusinessException(ResultCode.ITEM_NOT_FOUND);
        }
        if (!Integer.valueOf(ItemStatus.PENDING).equals(item.getStatus())) {
            throw new BusinessException(ResultCode.ITEM_STATUS_INVALID, "物品不在待审核状态");
        }
        int targetStatus = approved ? ItemStatus.ON_SALE : ItemStatus.OFF_SHELF;
        if (itemMapper.updateStatus(itemId, ItemStatus.PENDING, targetStatus) != 1) {
            throw new BusinessException(ResultCode.ITEM_STATUS_INVALID, "物品状态已变化，请刷新后重试");
        }
    }

    @Override
    public ItemDetailVO detail(Integer itemId) {
        if (itemId == null) {
            throw new BusinessException(ResultCode.ITEM_NOT_FOUND);
        }
        Item item = itemMapper.selectById(itemId);
        if (item == null || Integer.valueOf(1).equals(item.getIsDeleted())
                || Integer.valueOf(ItemStatus.DELETED).equals(item.getStatus())) {
            throw new BusinessException(ResultCode.ITEM_NOT_FOUND);
        }
        List<String> images = loadImages(item.getId());
        Category category = categoryMapper.selectById(item.getCategoryId());
        ItemDetailVO vo = new ItemDetailVO();
        vo.setId(item.getId());
        vo.setOwnerId(item.getOwnerId());
        vo.setTitle(item.getTitle());
        vo.setCategoryId(item.getCategoryId());
        vo.setCategoryName(category == null ? null : category.getCategoryName());
        vo.setConditionLevel(item.getConditionLevel());
        vo.setTradeMode(item.getTradeMode());
        vo.setExpectItem(item.getExpectItem());
        vo.setPrice(item.getPrice());
        vo.setCampus(item.getCampus());
        vo.setTradePlace(item.getTradePlace());
        vo.setDescription(item.getDescription());
        vo.setStatus(item.getStatus());
        vo.setViewCount(item.getViewCount());
        vo.setCreatedAt(formatTime(item.getCreatedAt()));
        vo.setImages(images);
        vo.setCoverUrl(images.isEmpty() ? null : images.get(0));
        return vo;
    }

    private Integer requireUserId(HttpSession session) {
        Object userId = session == null ? null : session.getAttribute(SessionKeys.USER_ID);
        if (!(userId instanceof Integer)) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        return (Integer) userId;
    }

    /**
     * 查询未删除物品并校验归属，不存在返回 30001，非本人返回 10002。
     */
    private Item requireOwnedItem(Integer userId, Integer itemId) {
        if (itemId == null) {
            throw new BusinessException(ResultCode.ITEM_NOT_FOUND);
        }
        Item item = itemMapper.selectById(itemId);
        if (item == null || Integer.valueOf(1).equals(item.getIsDeleted())
                || Integer.valueOf(ItemStatus.DELETED).equals(item.getStatus())) {
            throw new BusinessException(ResultCode.ITEM_NOT_FOUND);
        }
        if (!userId.equals(item.getOwnerId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "只能操作自己发布的物品");
        }
        return item;
    }

    private String requireTitle(String raw) {
        String title = raw == null ? "" : raw.trim();
        int length = title.length();
        if (length < TITLE_MIN_LENGTH || length > TITLE_MAX_LENGTH) {
            throw param("标题需为 4-60 个字");
        }
        return title;
    }

    private String requireCondition(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            throw param("成色需为 1-10 的整数");
        }
        String value = raw.trim();
        if ("全新".equals(value)) {
            return String.valueOf(CONDITION_MAX);
        }
        if (value.endsWith("成新")) {
            value = value.substring(0, value.length() - 2).trim();
        } else if (value.endsWith("成")) {
            value = value.substring(0, value.length() - 1).trim();
        }
        int level;
        try {
            level = Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            throw param("成色需为 1-10 的整数");
        }
        if (level < CONDITION_MIN || level > CONDITION_MAX) {
            throw param("成色需为 1-10 的整数");
        }
        return String.valueOf(level);
    }

    private String requireTradeMode(String raw) {
        String mode = TradeMode.normalize(raw);
        if (mode == null) {
            throw param("请选择流转方式");
        }
        if (!TradeMode.isValid(mode)) {
            throw param("流转方式不正确");
        }
        return mode;
    }

    private Integer requireCategory(Integer categoryId) {
        if (categoryId == null) {
            throw param("请选择物品分类");
        }
        if (categoryMapper.selectById(categoryId) == null) {
            throw param("分类不存在");
        }
        return categoryId;
    }

    private String normalizeExpectItem(String tradeMode, String raw) {
        String expectItem = raw == null ? null : raw.trim();
        if (TradeMode.EXCHANGE.equals(tradeMode)) {
            if (expectItem == null || expectItem.isEmpty()) {
                throw param("交换模式必须填写期望换取的物品");
            }
        }
        if (expectItem != null && expectItem.isEmpty()) {
            expectItem = null;
        }
        if (expectItem != null && expectItem.length() > EXPECT_ITEM_MAX_LENGTH) {
            throw param("期望物品不能超过 100 个字");
        }
        return expectItem;
    }

    private BigDecimal normalizePrice(String tradeMode, BigDecimal price) {
        if (TradeMode.EXCHANGE.equals(tradeMode)) {
            return BigDecimal.ZERO;
        }
        if (price == null) {
            throw param("寄售模式必须填写价格");
        }
        if (price.stripTrailingZeros().scale() > 2) {
            throw param("价格最多保留两位小数");
        }
        if (price.compareTo(MIN_PRICE) < 0) {
            throw param("价格必须大于 0");
        }
        if (price.compareTo(MAX_PRICE) > 0) {
            throw param("价格超出允许范围");
        }
        return price.setScale(2, java.math.RoundingMode.UNNECESSARY);
    }

    private String limitLength(String raw, int maxLength, String fieldName) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim();
        if (value.length() > maxLength) {
            throw param(fieldName + "不能超过 " + maxLength + " 个字");
        }
        return value.isEmpty() ? null : value;
    }

    private List<String> normalizeImages(List<String> images) {
        if (images == null || images.isEmpty()) {
            return Collections.emptyList();
        }
        LinkedHashSet<String> unique = new LinkedHashSet<>();
        for (String image : images) {
            String url = image == null ? "" : image.trim();
            if (url.isEmpty()) {
                continue;
            }
            if (url.length() > IMAGE_URL_MAX_LENGTH) {
                throw param("图片地址过长");
            }
            unique.add(url);
        }
        if (unique.size() > MAX_IMAGE_COUNT) {
            throw param("最多上传6张图片");
        }
        return new ArrayList<>(unique);
    }

    private void saveImages(Integer itemId, List<String> images) {
        if (images == null || images.isEmpty()) {
            return;
        }
        itemImageMapper.batchInsert(itemId, images);
    }

    private List<String> loadImages(Integer itemId) {
        List<ItemImage> rows = itemImageMapper.selectByItemId(itemId);
        if (rows == null || rows.isEmpty()) {
            return new ArrayList<>();
        }
        List<String> urls = new ArrayList<>(rows.size());
        for (ItemImage row : rows) {
            urls.add(row.getImgUrl());
        }
        return urls;
    }

    private Map<Integer, List<String>> groupImages(List<Item> items) {
        List<Integer> ids = new ArrayList<>(items.size());
        for (Item item : items) {
            ids.add(item.getId());
        }
        Map<Integer, List<String>> imageMap = new HashMap<>();
        List<ItemImage> rows = itemImageMapper.selectByItemIds(ids);
        if (rows == null) {
            return imageMap;
        }
        for (ItemImage row : rows) {
            imageMap.computeIfAbsent(row.getItemId(), key -> new ArrayList<>()).add(row.getImgUrl());
        }
        return imageMap;
    }

    private Map<Integer, String> loadCategoryNames(List<Item> items) {
        LinkedHashSet<Integer> ids = new LinkedHashSet<>();
        for (Item item : items) {
            if (item.getCategoryId() != null) {
                ids.add(item.getCategoryId());
            }
        }
        Map<Integer, String> names = new HashMap<>();
        if (ids.isEmpty()) {
            return names;
        }
        List<Category> categories = categoryMapper.selectByIds(new ArrayList<>(ids));
        if (categories == null) {
            return names;
        }
        for (Category category : categories) {
            names.put(category.getId(), category.getCategoryName());
        }
        return names;
    }

    private MyItemVO toMyItem(Item item, Map<Integer, List<String>> imageMap,
                              Map<Integer, String> categoryNames) {
        MyItemVO vo = new MyItemVO();
        vo.setId(item.getId());
        vo.setTitle(item.getTitle());
        vo.setCategoryId(item.getCategoryId());
        vo.setCategoryName(categoryNames.get(item.getCategoryId()));
        vo.setConditionLevel(item.getConditionLevel());
        vo.setTradeMode(item.getTradeMode());
        vo.setExpectItem(item.getExpectItem());
        vo.setPrice(item.getPrice());
        vo.setCampus(item.getCampus());
        vo.setStatus(item.getStatus());
        vo.setCreatedAt(formatTime(item.getCreatedAt()));
        List<String> images = imageMap.get(item.getId());
        if (images == null) {
            images = new ArrayList<>();
        }
        vo.setImages(images);
        vo.setCoverUrl(images.isEmpty() ? null : images.get(0));
        return vo;
    }

    private String formatTime(LocalDateTime time) {
        return time == null ? null : time.format(TIME_FORMAT);
    }

    private boolean sameText(String left, String right) {
        return left == null ? right == null : left.equals(right);
    }

    private BusinessException param(String message) {
        return new BusinessException(ResultCode.PARAM_ERROR, message);
    }
}