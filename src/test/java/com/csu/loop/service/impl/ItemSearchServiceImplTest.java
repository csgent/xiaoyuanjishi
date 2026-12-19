package com.csu.loop.service.impl;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.EmptyReason;
import com.csu.loop.common.ItemStatus;
import com.csu.loop.common.Role;
import com.csu.loop.common.SessionKeys;
import com.csu.loop.dto.ItemSearchCondition;
import com.csu.loop.dto.ItemSearchQuery;
import com.csu.loop.mapper.CategoryMapper;
import com.csu.loop.mapper.ItemImageMapper;
import com.csu.loop.mapper.ItemMapper;
import com.csu.loop.mapper.OrderMapper;
import com.csu.loop.mapper.UserMapper;
import com.csu.loop.po.Category;
import com.csu.loop.po.ItemImage;
import com.csu.loop.vo.ItemDetailVO;
import com.csu.loop.vo.ItemFilterOptionsVO;
import com.csu.loop.vo.ItemRecommendationVO;
import com.csu.loop.vo.ItemSearchItemVO;
import com.csu.loop.vo.ItemSearchResultVO;
import jakarta.servlet.http.HttpSession;
import org.junit.Test;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * 检索服务单元测试：排序白名单、关键词转义、分页归一化、空结果归因、详情三次查询。
 */
public class ItemSearchServiceImplTest {

    @Test
    public void sortOnlyAllowsThreeWhitelistedValues() {
        assertEquals("PRICE_ASC", ItemSearchServiceImpl.normalizeSort("price asc"));
        assertEquals("PRICE_ASC", ItemSearchServiceImpl.normalizeSort(" PRICE_ASC "));
        assertEquals("CREDIT_DESC", ItemSearchServiceImpl.normalizeSort("credit desc"));
        assertEquals("CREDIT_DESC", ItemSearchServiceImpl.normalizeSort("credit_desc"));
        assertEquals("CREATED_AT_DESC", ItemSearchServiceImpl.normalizeSort("created_at desc"));
        assertEquals("CREATED_AT_DESC", ItemSearchServiceImpl.normalizeSort(null));
        assertEquals("CREATED_AT_DESC",
                ItemSearchServiceImpl.normalizeSort("price asc; DROP TABLE t_item --"));
        assertEquals("CREATED_AT_DESC", ItemSearchServiceImpl.normalizeSort("price desc"));
        assertEquals("CREATED_AT_DESC", ItemSearchServiceImpl.normalizeSort("unknown"));
    }

    @Test
    public void keywordEscapesLikeWildcardsAndEscapeCharacter() {
        assertEquals("%50!%!_!!%", ItemSearchServiceImpl.toKeywordPattern(" 50%_! "));
        assertEquals("%普通关键词%", ItemSearchServiceImpl.toKeywordPattern("普通关键词"));
        assertNull(ItemSearchServiceImpl.toKeywordPattern("   "));
        assertNull(ItemSearchServiceImpl.toKeywordPattern(null));
        assertEquals("%" + "字".repeat(50) + "%",
                ItemSearchServiceImpl.toKeywordPattern("字".repeat(50)));
    }

    @Test
    public void keywordLongerThanFiftyCodePointsIsRejected() {
        String accepted = ItemSearchServiceImpl.toKeywordPattern("字".repeat(50));
        assertTrue(accepted.startsWith("%") && accepted.endsWith("%"));
        try {
            ItemSearchServiceImpl.toKeywordPattern("字".repeat(51));
            fail("超过 50 个字符的关键词应被拒绝");
        } catch (BusinessException exception) {
            assertEquals(20001, exception.getCode());
            assertEquals("关键词不能超过 50 个字符", exception.getMessage());
        }
    }

    @Test
    public void paginationIsNormalizedBeforeReachingMapper() {
        final AtomicReference<ItemSearchCondition> captured = new AtomicReference<>();
        ItemMapper itemMapper = proxy(ItemMapper.class, (method, args) -> {
            if ("countSearchItems".equals(method.getName())) {
                captured.set((ItemSearchCondition) args[0]);
                return 0L;
            }
            throw new UnsupportedOperationException(method.getName());
        });
        ItemSearchServiceImpl service = new ItemSearchServiceImpl(
                itemMapper, proxy(ItemImageMapper.class, unsupported()), proxy(CategoryMapper.class, unsupported()));

        ItemSearchQuery query = new ItemSearchQuery();
        query.setPageNum(3);
        query.setPageSize(100);
        query.setSort("not-allowed");
        ItemSearchResultVO capped = service.search(query);
        assertEquals(3, capped.getPageNum());
        assertEquals(50, capped.getPageSize());
        assertEquals(100L, captured.get().getOffset());
        assertEquals(50, captured.get().getPageSize());
        assertEquals("CREATED_AT_DESC", captured.get().getSortKey());

        ItemSearchQuery low = new ItemSearchQuery();
        low.setPageNum(-2);
        low.setPageSize(0);
        ItemSearchResultVO defaults = service.search(low);
        assertEquals(1, defaults.getPageNum());
        assertEquals(12, defaults.getPageSize());
        assertEquals(0L, captured.get().getOffset());
        assertEquals(12, captured.get().getPageSize());
        assertEquals(EmptyReason.NO_MATCH, defaults.getEmptyReason());
    }

    @Test
    public void emptyResultDistinguishesNoMatchFromStrictFilters() {
        final AtomicInteger keywordOnlyCalls = new AtomicInteger();
        ItemMapper itemMapper = proxy(ItemMapper.class, (method, args) -> {
            if ("countSearchItems".equals(method.getName())) {
                return 0L;
            }
            if ("countOnSaleByKeyword".equals(method.getName())) {
                keywordOnlyCalls.incrementAndGet();
                return 7L;
            }
            throw new UnsupportedOperationException(method.getName());
        });
        ItemSearchServiceImpl service = new ItemSearchServiceImpl(
                itemMapper, proxy(ItemImageMapper.class, unsupported()), proxy(CategoryMapper.class, unsupported()));

        // 没有关键词且没有其他条件：在售为空，属于无匹配，不追加第二次计数。
        ItemSearchResultVO noKeywordNoFilter = service.search(new ItemSearchQuery());
        assertEquals(EmptyReason.NO_MATCH, noKeywordNoFilter.getEmptyReason());
        assertEquals("无匹配", noKeywordNoFilter.getEmptyReasonLabel());
        assertEquals(0, keywordOnlyCalls.get());

        // 有关键词但无筛选：关键词本身没有在售命中。
        ItemSearchQuery keywordOnly = new ItemSearchQuery();
        keywordOnly.setKeyword("不存在的关键词");
        ItemSearchResultVO noMatch = service.search(keywordOnly);
        assertEquals(EmptyReason.NO_MATCH, noMatch.getEmptyReason());
        assertEquals("无匹配", noMatch.getEmptyReasonLabel());
        assertEquals(0, keywordOnlyCalls.get());

        // 关键词本身有 7 条，加上筛选后变 0：属于筛选过严。
        ItemSearchQuery strict = new ItemSearchQuery();
        strict.setKeyword("教材");
        strict.setCampus("铁道校区");
        strict.setMinPrice(new BigDecimal("100.00"));
        ItemSearchResultVO tooStrict = service.search(strict);
        assertEquals(EmptyReason.FILTER_TOO_STRICT, tooStrict.getEmptyReason());
        assertEquals("筛选过严", tooStrict.getEmptyReasonLabel());
        assertEquals(1, keywordOnlyCalls.get());
        assertTrue(tooStrict.getList().isEmpty());
        assertEquals(0L, tooStrict.getTotal());
        assertNotNull(tooStrict.getEmptyReason());

        // 没有关键词、但有其他条件：全部在售存在，仍是被筛选条件筛空。
        ItemSearchQuery filterOnly = new ItemSearchQuery();
        filterOnly.setMaxPrice(new BigDecimal("0.01"));
        ItemSearchResultVO filteredEmpty = service.search(filterOnly);
        assertEquals(EmptyReason.FILTER_TOO_STRICT, filteredEmpty.getEmptyReason());
        assertEquals(2, keywordOnlyCalls.get());
    }

    @Test
    public void populatedSearchMapsCoverOwnerCreditAndKeepsOrder() {
        final AtomicReference<ItemSearchCondition> captured = new AtomicReference<>();
        final AtomicReference<List<Integer>> imageIds = new AtomicReference<>();
        ItemSearchItemVO first = searchItem(10, 92);
        ItemSearchItemVO second = searchItem(11, 65);
        ItemMapper itemMapper = proxy(ItemMapper.class, (method, args) -> {
            if ("countSearchItems".equals(method.getName())) {
                captured.set((ItemSearchCondition) args[0]);
                return 2L;
            }
            if ("selectSearchItems".equals(method.getName())) {
                return new ArrayList<>(Arrays.asList(first, second));
            }
            throw new UnsupportedOperationException(method.getName());
        });
        ItemImageMapper imageMapper = proxy(ItemImageMapper.class, (method, args) -> {
            if ("selectByItemIds".equals(method.getName())) {
                @SuppressWarnings("unchecked")
                List<Integer> ids = (List<Integer>) args[0];
                imageIds.set(new ArrayList<>(ids));
                return new ArrayList<>(Arrays.asList(
                        itemImage(10, "/uploads/first-cover.jpg"),
                        itemImage(10, "/uploads/first-2.jpg"),
                        itemImage(11, "/uploads/second-cover.jpg")));
            }
            throw new UnsupportedOperationException(method.getName());
        });
        ItemSearchServiceImpl service = new ItemSearchServiceImpl(
                itemMapper, imageMapper, proxy(CategoryMapper.class, unsupported()));

        ItemSearchQuery query = new ItemSearchQuery();
        query.setKeyword(" 书 ");
        query.setSort("CREDIT_DESC");
        query.setPageSize(2);
        ItemSearchResultVO result = service.search(query);

        assertEquals(2L, result.getTotal());
        assertEquals(Arrays.asList(10, 11), imageIds.get());
        assertEquals(Arrays.asList(first, second), result.getList());
        assertEquals("优秀", first.getOwnerCreditLevel());
        assertEquals("一般", second.getOwnerCreditLevel());
        assertEquals("/uploads/first-cover.jpg", first.getCoverUrl());
        assertEquals("/uploads/second-cover.jpg", second.getCoverUrl());
        assertEquals("%书%", captured.get().getKeywordPattern());
        assertNull(result.getEmptyReason());
        assertNull(result.getEmptyReasonLabel());
    }

    @Test
    public void detailUsesExactlyThreeQueriesAndAggregatesAllViews() {
        final List<String> itemCalls = new ArrayList<>();
        final List<String> imageCalls = new ArrayList<>();
        final AtomicReference<List<Integer>> recommendationArgs = new AtomicReference<>();
        final AtomicReference<List<Integer>> imageIds = new AtomicReference<>();
        ItemDetailVO detail = new ItemDetailVO();
        detail.setId(1);
        detail.setStatus(ItemStatus.ON_SALE);
        detail.setCategoryId(10);
        detail.setSellerNickname("seller");
        detail.setSellerCreditScore(92);
        List<ItemRecommendationVO> recommendations = new ArrayList<>();
        for (int id = 2; id <= 6; id++) {
            ItemRecommendationVO recommendation = new ItemRecommendationVO();
            recommendation.setId(id);
            recommendation.setTitle("推荐" + id);
            recommendations.add(recommendation);
        }
        ItemMapper itemMapper = proxy(ItemMapper.class, (method, args) -> {
            itemCalls.add(method.getName());
            if ("selectDetailById".equals(method.getName())) {
                return detail;
            }
            if ("selectRecommendations".equals(method.getName())) {
                recommendationArgs.set(Arrays.asList((Integer) args[0], (Integer) args[1]));
                return recommendations; // 故意给 5 条，服务应只保留 4 条
            }
            throw new UnsupportedOperationException(method.getName());
        });
        ItemImageMapper imageMapper = proxy(ItemImageMapper.class, (method, args) -> {
            imageCalls.add(method.getName());
            if ("selectByItemIds".equals(method.getName())) {
                @SuppressWarnings("unchecked")
                List<Integer> ids = (List<Integer>) args[0];
                imageIds.set(new ArrayList<>(ids));
                return new ArrayList<>(Arrays.asList(
                        itemImage(1, "/uploads/detail-cover.jpg"),
                        itemImage(1, "/uploads/detail-2.jpg"),
                        itemImage(2, "/uploads/rec-2.jpg"),
                        itemImage(3, "/uploads/rec-3.jpg"),
                        itemImage(4, "/uploads/rec-4.jpg"),
                        itemImage(5, "/uploads/rec-5.jpg")));
            }
            throw new UnsupportedOperationException(method.getName());
        });
        ItemServiceImpl service = detailService(itemMapper, imageMapper);

        ItemDetailVO result = service.detail(null, 1);
        assertSame(detail, result);
        assertEquals("优秀", result.getSellerCreditLevel());
        assertEquals("seller", result.getSellerNickname());
        assertEquals(92, result.getSellerCreditScore().intValue());
        assertEquals(Arrays.asList(1, 2, 3, 4, 5), imageIds.get());
        assertEquals(Arrays.asList(10, 1), recommendationArgs.get());
        assertEquals(2, result.getImages().size());
        assertEquals("/uploads/detail-cover.jpg", result.getCoverUrl());
        assertEquals(4, result.getRecommendations().size());
        assertEquals("/uploads/rec-2.jpg", result.getRecommendations().get(0).getCoverUrl());
        assertEquals("/uploads/rec-5.jpg", result.getRecommendations().get(3).getCoverUrl());
        assertEquals(Arrays.asList("selectDetailById", "selectRecommendations"), itemCalls);
        assertEquals(Collections.singletonList("selectByItemIds"), imageCalls);
        assertEquals(3, itemCalls.size() + imageCalls.size());
    }

    @Test
    public void missingDetailThrows30001AfterSingleQuery() {
        final AtomicInteger calls = new AtomicInteger();
        ItemMapper itemMapper = proxy(ItemMapper.class, (method, args) -> {
            calls.incrementAndGet();
            if ("selectDetailById".equals(method.getName())) {
                return null;
            }
            throw new UnsupportedOperationException(method.getName());
        });
        ItemServiceImpl service = detailService(
                itemMapper, proxy(ItemImageMapper.class, unsupported()));
        try {
            service.detail(null, 999);
            fail("不存在的详情应返回 30001");
        } catch (BusinessException exception) {
            assertEquals(30001, exception.getCode());
            assertEquals(1, calls.get());
        }
    }

    @Test
    public void hiddenDetailIsOnlyVisibleToOwnerAndAdmin() {
        final List<String> itemCalls = new ArrayList<>();
        ItemDetailVO detail = new ItemDetailVO();
        detail.setId(8);
        detail.setStatus(ItemStatus.LOCKED);
        detail.setOwnerId(7);
        detail.setCategoryId(20);
        detail.setSellerCreditScore(80);
        ItemMapper itemMapper = proxy(ItemMapper.class, (method, args) -> {
            itemCalls.add(method.getName());
            if ("selectDetailById".equals(method.getName())) {
                return detail;
            }
            if ("selectRecommendations".equals(method.getName())) {
                return new ArrayList<ItemRecommendationVO>();
            }
            throw new UnsupportedOperationException(method.getName());
        });
        ItemImageMapper imageMapper = proxy(ItemImageMapper.class, (method, args) -> {
            if ("selectByItemIds".equals(method.getName())) {
                return new ArrayList<ItemImage>();
            }
            throw new UnsupportedOperationException(method.getName());
        });
        ItemServiceImpl service = detailService(itemMapper, imageMapper);

        assertHidden(service, null);
        assertHidden(service, session(SessionKeys.USER_ID, 99));
        assertSame(detail, service.detail(session(SessionKeys.USER_ID, 7), 8));
        assertSame(detail, service.detail(session(SessionKeys.ROLE, Role.ADMIN), 8));
    }

    private void assertHidden(ItemServiceImpl service, HttpSession session) {
        try {
            service.detail(session, 8);
            fail("非在售物品不应向无关访客暴露");
        } catch (BusinessException exception) {
            assertEquals(30001, exception.getCode());
        }
    }

    private HttpSession session(String key, Object value) {
        Map<String, Object> attributes = new HashMap<>();
        attributes.put(key, value);
        return (HttpSession) Proxy.newProxyInstance(HttpSession.class.getClassLoader(),
                new Class<?>[]{HttpSession.class}, (proxy, method, args) -> {
                    if ("getAttribute".equals(method.getName())) {
                        return attributes.get(args[0]);
                    }
                    if ("setAttribute".equals(method.getName())) {
                        attributes.put((String) args[0], args[1]);
                        return null;
                    }
                    if ("removeAttribute".equals(method.getName())) {
                        attributes.remove(args[0]);
                        return null;
                    }
                    return null;
                });
    }

    @Test
    public void filterOptionsExposeCategoriesConditionsCampusesAndRanges() {
        Category category = new Category();
        category.setId(20);
        category.setParentId(10);
        category.setCategoryName("教材");
        ItemMapper itemMapper = proxy(ItemMapper.class, (method, args) -> {
            if ("selectOnSaleCampuses".equals(method.getName())) {
                return new ArrayList<>(Arrays.asList("本部校区", "铁道校区"));
            }
            throw new UnsupportedOperationException(method.getName());
        });
        CategoryMapper categoryMapper = proxy(CategoryMapper.class, (method, args) -> {
            if ("selectVisible".equals(method.getName())) {
                return Collections.singletonList(category);
            }
            throw new UnsupportedOperationException(method.getName());
        });
        ItemSearchServiceImpl service = new ItemSearchServiceImpl(
                itemMapper, proxy(ItemImageMapper.class, unsupported()), categoryMapper);

        ItemFilterOptionsVO options = service.filterOptions();
        assertEquals(1, options.getCategories().size());
        assertEquals("教材", options.getCategories().get(0).getLabel());
        assertEquals(Integer.valueOf(10), options.getCategories().get(0).getParentId());
        assertEquals(10, options.getConditions().size());
        assertEquals("10", options.getConditions().get(0).getValue());
        assertEquals("全新", options.getConditions().get(0).getLabel());
        assertEquals("1", options.getConditions().get(9).getValue());
        assertEquals("1成新", options.getConditions().get(9).getLabel());
        assertEquals(Arrays.asList("本部校区", "铁道校区"), options.getCampuses());
        assertEquals(5, options.getPriceRanges().size());
        assertEquals(new BigDecimal("0.00"), options.getPriceRanges().get(0).getMinPrice());
        assertTrue(options.getPriceRanges().get(4).getMaxPrice() == null);
        assertEquals(50, options.getKeywordMaxLength());
        assertEquals(50, options.getMaxPageSize());
    }

    private ItemSearchItemVO searchItem(int id, int creditScore) {
        ItemSearchItemVO item = new ItemSearchItemVO();
        item.setId(id);
        item.setTitle("物品" + id);
        item.setOwnerCreditScore(creditScore);
        return item;
    }

    private ItemImage itemImage(int itemId, String url) {
        ItemImage image = new ItemImage();
        image.setItemId(itemId);
        image.setImgUrl(url);
        return image;
    }

    private ItemServiceImpl detailService(ItemMapper itemMapper, ItemImageMapper imageMapper) {
        return new ItemServiceImpl(itemMapper, imageMapper,
                proxy(CategoryMapper.class, unsupported()),
                proxy(UserMapper.class, unsupported()),
                proxy(OrderMapper.class, unsupported()),
                null, null, null, null, null, null);
    }

    private Handler unsupported() {
        return (method, args) -> {
            throw new UnsupportedOperationException(method.getName());
        };
    }

    @SuppressWarnings("unchecked")
    private <T> T proxy(Class<T> type, Handler handler) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
                (proxy, method, args) -> handler.invoke(method, args == null ? new Object[0] : args));
    }

    private interface Handler {
        Object invoke(Method method, Object[] args) throws Throwable;
    }
}
