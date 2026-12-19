package com.csu.loop.service.impl;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.SessionKeys;
import com.csu.loop.common.cache.RedisSafeTemplate;
import com.csu.loop.dto.BehaviorTrackRequest;
import com.csu.loop.mapper.CategoryMapper;
import com.csu.loop.mapper.ItemMapper;
import com.csu.loop.mapper.RecommendationMapper;
import com.csu.loop.mapper.UserMapper;
import com.csu.loop.po.Category;
import com.csu.loop.po.Item;
import com.csu.loop.po.RecommendationCandidate;
import com.csu.loop.po.User;
import com.csu.loop.vo.HomeRecommendationVO;
import com.csu.loop.vo.RecommendedItemVO;
import com.csu.loop.vo.TrackResultVO;
import jakarta.servlet.http.HttpSession;
import org.junit.Test;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * 首页推荐与行为上报单元测试：权重、TTL、中文理由、冷启动与 Redis 降级。
 */
public class RecommendationServiceImplTest {

    @Test
    public void trackWritesLeafAndParentTagWeightsWithThirtyDayTtl() {
        Map<String, Double> weights = Map.of(
                "view", 1D,
                "favorite", 3D,
                "publish", 5D);
        for (Map.Entry<String, Double> expected : weights.entrySet()) {
            FakeRedis redis = new FakeRedis();
            RecommendationServiceImpl service = service(redis, new MapperData(), session(2));
            BehaviorTrackRequest request = new BehaviorTrackRequest();
            request.setItemId(501);
            request.setAction(expected.getKey());

            TrackResultVO result = service.track(session(2), request);

            assertTrue(result.isTracked());
            assertEquals(Arrays.asList("手机平板", "数码电子"), result.getTagNames());
            assertEquals(2, redis.writes.size());
            for (Write write : redis.writes) {
                assertEquals("loop:tag:user:2", write.key);
                assertEquals(Duration.ofDays(30), write.ttl);
                assertEquals(expected.getValue(), write.delta, 0.0001D);
            }
            assertEquals("17", redis.writes.get(0).member);
            assertEquals("2", redis.writes.get(1).member);
        }
    }

    @Test
    public void trackDegradesWhenRedisWriteFails() {
        FakeRedis redis = new FakeRedis();
        redis.failWrites = true;
        RecommendationServiceImpl service = service(redis, new MapperData(), session(2));
        BehaviorTrackRequest request = new BehaviorTrackRequest();
        request.setItemId(501);
        request.setAction("view");

        TrackResultVO result = service.track(session(2), request);

        assertFalse(result.isTracked());
        assertEquals(Arrays.asList("手机平板", "数码电子"), result.getTagNames());
        assertEquals(1, redis.writes.size());
    }

    @Test
    public void trackRejectsUnknownActionAndMissingItem() {
        MapperData data = new MapperData();
        RecommendationServiceImpl service = service(new FakeRedis(), data, session(2));
        BehaviorTrackRequest badAction = new BehaviorTrackRequest();
        badAction.setItemId(501);
        badAction.setAction("share");
        try {
            service.track(session(2), badAction);
            fail("非法行为类型应被拒绝");
        } catch (BusinessException exception) {
            assertEquals(20001, exception.getCode());
        }

        BehaviorTrackRequest missingItem = new BehaviorTrackRequest();
        missingItem.setItemId(9999);
        missingItem.setAction("view");
        try {
            service.track(session(2), missingItem);
            fail("不存在的物品不能上报行为");
        } catch (BusinessException exception) {
            assertEquals(30001, exception.getCode());
        }
    }

    @Test
    public void homeRanksByWeightAndUsesChineseMatchedTagNamesInReason() {
        MapperData data = new MapperData();
        data.candidates.put(101, candidate(101, 17, 2, "手机平板", "数码电子",
                LocalDateTime.now().minusDays(30), 20));
        data.candidates.put(102, candidate(102, 18, 2, "电脑配件", "数码电子",
                LocalDateTime.now().minusHours(1), 50));
        data.candidates.put(103, candidate(103, 21, 3, "收纳整理", "生活用品",
                LocalDateTime.now().minusHours(1), 10));
        data.byTag.put(17, Collections.singletonList(data.candidates.get(101)));
        data.byTag.put(2, Arrays.asList(data.candidates.get(102), data.candidates.get(101)));
        FakeRedis redis = new FakeRedis();
        redis.topTags.put("loop:tag:user:2", new LinkedHashSet<>(Arrays.asList("17", "2")));
        redis.scores.put("loop:tag:user:2", Map.of("17", 5D, "2", 1D));

        HomeRecommendationVO result = service(redis, data, session(2)).home(session(2));

        assertEquals("personalized", result.getStrategy());
        assertEquals("为你推荐", result.getStrategyLabel());
        assertEquals("本部", result.getCampus());
        assertEquals(2, result.getList().size());
        RecommendedItemVO first = result.getList().get(0);
        assertEquals(Integer.valueOf(101), first.getId());
        assertEquals(Arrays.asList("手机平板", "数码电子"), first.getMatchedTagNames());
        assertEquals("因为你常看「手机平板」「数码电子」", first.getReason());
        assertEquals("因为你关注「数码电子」", result.getList().get(1).getReason());
        assertFalse(first.getReason().contains("17"));
        assertTrue(first.getScore() > result.getList().get(1).getScore());
    }

    @Test
    public void homeSortsSameWeightByFreshnessAndReturnsAtMostEight() {
        MapperData data = new MapperData();
        List<RecommendationCandidate> recalled = new ArrayList<>();
        for (int id = 200; id < 210; id++) {
            LocalDateTime createdAt = id == 200
                    ? LocalDateTime.now().minusDays(30)
                    : LocalDateTime.now().minusHours(1);
            RecommendationCandidate candidate = candidate(id, 17, 2, "手机平板", "数码电子",
                    createdAt, 10);
            recalled.add(candidate);
            data.candidates.put(id, candidate);
        }
        data.byTag.put(17, recalled);
        FakeRedis redis = new FakeRedis();
        redis.topTags.put("loop:tag:user:2", new LinkedHashSet<>(Collections.singletonList("17")));
        redis.scores.put("loop:tag:user:2", Map.of("17", 5D));

        HomeRecommendationVO result = service(redis, data, session(2)).home(session(2));

        assertEquals(8, result.getList().size());
        assertEquals(Integer.valueOf(209), result.getList().get(0).getId());
        assertFalse(result.getList().stream()
                .anyMatch(item -> Integer.valueOf(200).equals(item.getId())));
    }

    @Test
    public void coldStartReturnsCampusHotListInRedisOrderWithEightItems() {
        MapperData data = new MapperData();
        for (int id = 301; id <= 310; id++) {
            RecommendationCandidate candidate = candidate(id, 17, 2, "手机平板", "数码电子",
                    LocalDateTime.now().minusHours(id - 300), id);
            data.candidates.put(id, candidate);
            data.hotCandidates.add(candidate);
        }
        data.byId = Arrays.asList(data.candidates.get(301), data.candidates.get(302));
        FakeRedis redis = new FakeRedis();
        redis.topTags.put("loop:tag:user:2", new LinkedHashSet<>());
        redis.hotLists.put("loop:hot:本部", new LinkedHashSet<>(Arrays.asList("302", "301", "999")));

        HomeRecommendationVO result = service(redis, data, session(2)).home(session(2));

        assertEquals("hotlist", result.getStrategy());
        assertEquals("当前为热门推荐", result.getStrategyLabel());
        assertEquals("本部", result.getCampus());
        assertEquals(8, result.getList().size());
        assertEquals(Integer.valueOf(302), result.getList().get(0).getId());
        assertEquals(Integer.valueOf(301), result.getList().get(1).getId());
        assertEquals("本校区热门推荐", result.getList().get(0).getReason());
        assertEquals(8, result.getList().stream().map(RecommendedItemVO::getId).distinct().count());
    }

    @Test
    public void redisFailureFallsBackToDatabaseHotListWithoutThrowing() {
        MapperData data = new MapperData();
        for (int id = 401; id <= 410; id++) {
            RecommendationCandidate candidate = candidate(id, 17, 2, "手机平板", "数码电子",
                    LocalDateTime.now().minusHours(id - 400), id);
            data.hotCandidates.add(candidate);
        }
        FakeRedis redis = new FakeRedis();
        redis.failReads = true;

        HomeRecommendationVO result = service(redis, data, session(2)).home(session(2));

        assertNotNull(result);
        assertEquals("hotlist", result.getStrategy());
        assertEquals("当前为热门推荐", result.getStrategyLabel());
        assertEquals("本部", result.getCampus());
        assertEquals(8, result.getList().size());
        assertEquals(Integer.valueOf(401), result.getList().get(0).getId());
        assertEquals(0, data.recallCalls);
        assertEquals(0, data.byIdCalls);
    }

    @Test
    public void anonymousVisitorGetsDefaultCampusHotList() {
        MapperData data = new MapperData();
        data.hotCandidates.add(candidate(451, 17, 2, "手机平板", "数码电子",
                LocalDateTime.now().minusHours(1), 10));

        HomeRecommendationVO result = service(new FakeRedis(), data, null).home(null);

        assertEquals("hotlist", result.getStrategy());
        assertEquals("本部", result.getCampus());
        assertEquals(1, result.getList().size());
    }

    private static RecommendationServiceImpl service(FakeRedis redis, MapperData data,
                                                    HttpSession ignoredSession) {
        RecommendationMapper recommendationMapper = proxy(RecommendationMapper.class,
                (method, args) -> data.recommendation(method.getName(), args));
        ItemMapper itemMapper = proxy(ItemMapper.class, (method, args) -> {
            if ("selectById".equals(method.getName())) {
                return data.items.get(args[0]);
            }
            throw new UnsupportedOperationException(method.getName());
        });
        CategoryMapper categoryMapper = proxy(CategoryMapper.class, (method, args) -> {
            if ("selectById".equals(method.getName())) {
                return data.categories.get(args[0]);
            }
            throw new UnsupportedOperationException(method.getName());
        });
        UserMapper userMapper = proxy(UserMapper.class, (method, args) -> {
            if ("selectById".equals(method.getName())) {
                return data.users.get(args[0]);
            }
            throw new UnsupportedOperationException(method.getName());
        });
        return new RecommendationServiceImpl(redis, recommendationMapper, itemMapper,
                categoryMapper, userMapper);
    }

    private static HttpSession session(Integer userId) {
        return (HttpSession) Proxy.newProxyInstance(
                HttpSession.class.getClassLoader(),
                new Class<?>[]{HttpSession.class},
                (proxy, method, args) -> {
                    if ("getAttribute".equals(method.getName())) {
                        return SessionKeys.USER_ID.equals(args[0]) ? userId : null;
                    }
                    if ("toString".equals(method.getName())) {
                        return "FakeHttpSession";
                    }
                    return null;
                });
    }

    private static <T> T proxy(Class<T> type, InvocationHandlerLike handler) {
        Object instance = Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
                (proxy, method, args) -> handler.handle(method, args));
        return type.cast(instance);
    }

    private static RecommendationCandidate candidate(int id, int categoryId, int parentId,
                                                     String categoryName, String parentName,
                                                     LocalDateTime createdAt, int viewCount) {
        RecommendationCandidate candidate = new RecommendationCandidate();
        candidate.setId(id);
        candidate.setTitle("测试物品" + id);
        candidate.setCoverUrl("/static/img/items/" + id + ".jpg");
        candidate.setPrice(new BigDecimal("19.90"));
        candidate.setConditionLevel("九成新");
        candidate.setTradeMode("consign");
        candidate.setCampus("本部");
        candidate.setCategoryId(categoryId);
        candidate.setCategoryName(categoryName);
        candidate.setParentCategoryId(parentId);
        candidate.setParentCategoryName(parentName);
        candidate.setOwnerId(1);
        candidate.setOwnerName("测试同学");
        candidate.setCreatedAt(createdAt);
        candidate.setViewCount(viewCount);
        return candidate;
    }

    private static final class MapperData {
        private final Map<Integer, Item> items = new LinkedHashMap<>();
        private final Map<Integer, Category> categories = new LinkedHashMap<>();
        private final Map<Integer, User> users = new LinkedHashMap<>();
        private final Map<Integer, RecommendationCandidate> candidates = new LinkedHashMap<>();
        private final Map<Integer, List<RecommendationCandidate>> byTag = new LinkedHashMap<>();
        private final List<RecommendationCandidate> hotCandidates = new ArrayList<>();
        private List<RecommendationCandidate> byId = new ArrayList<>();
        private int recallCalls;
        private int byIdCalls;

        private MapperData() {
            Item item = new Item();
            item.setId(501);
            item.setTitle("九成新手机");
            item.setCategoryId(17);
            item.setIsDeleted(0);
            items.put(501, item);

            Category leaf = new Category();
            leaf.setId(17);
            leaf.setCategoryName("手机平板");
            leaf.setParentId(2);
            categories.put(17, leaf);
            Category parent = new Category();
            parent.setId(2);
            parent.setCategoryName("数码电子");
            parent.setParentId(0);
            categories.put(2, parent);

            User user = new User();
            user.setId(2);
            user.setCampus("本部");
            users.put(2, user);
        }

        @SuppressWarnings("unchecked")
        private Object recommendation(String method, Object[] args) {
            if ("selectCandidatesByTag".equals(method)) {
                recallCalls++;
                List<RecommendationCandidate> recalled = byTag.get(args[1]);
                return recalled == null ? Collections.emptyList() : recalled;
            }
            if ("selectHotCandidates".equals(method)) {
                return hotCandidates;
            }
            if ("selectCandidatesByIds".equals(method)) {
                byIdCalls++;
                return byId;
            }
            throw new UnsupportedOperationException(method);
        }
    }

    private static final class FakeRedis extends RedisSafeTemplate {
        private final Map<String, Set<String>> topTags = new LinkedHashMap<>();
        private final Map<String, Map<String, Double>> scores = new LinkedHashMap<>();
        private final Map<String, Set<String>> hotLists = new LinkedHashMap<>();
        private final List<Write> writes = new ArrayList<>();
        private boolean failReads;
        private boolean failWrites;
        private boolean degraded;

        private FakeRedis() {
            super(null);
        }

        @Override
        public Set<String> zrevrange(String key, long start, long end) {
            if (failReads) {
                degraded = true;
                throw new IllegalStateException("Redis 不可用");
            }
            degraded = false;
            Set<String> members = topTags.containsKey(key) ? topTags.get(key) : hotLists.get(key);
            if (members == null) {
                return Collections.emptySet();
            }
            List<String> ordered = new ArrayList<>(members);
            int from = (int) Math.max(0, start);
            int to = (int) Math.min(ordered.size() - 1L, end);
            if (from > to) {
                return Collections.emptySet();
            }
            return new LinkedHashSet<>(ordered.subList(from, to + 1));
        }

        @Override
        public Double zscore(String key, String member) {
            Map<String, Double> keyScores = scores.get(key);
            return keyScores == null ? null : keyScores.get(member);
        }

        @Override
        public Double zincrby(String key, String member, double delta, Duration ttl) {
            writes.add(new Write(key, member, delta, ttl));
            if (failWrites) {
                degraded = true;
                return null;
            }
            degraded = false;
            Map<String, Double> keyScores = scores.computeIfAbsent(key, k -> new LinkedHashMap<>());
            double score = keyScores.getOrDefault(member, 0D) + delta;
            keyScores.put(member, score);
            return score;
        }

        @Override
        public boolean isDegraded() {
            return degraded;
        }
    }

    private static final class Write {
        private final String key;
        private final String member;
        private final double delta;
        private final Duration ttl;

        private Write(String key, String member, double delta, Duration ttl) {
            this.key = key;
            this.member = member;
            this.delta = delta;
            this.ttl = ttl;
        }
    }

    @FunctionalInterface
    private interface InvocationHandlerLike {
        Object handle(java.lang.reflect.Method method, Object[] args) throws Throwable;
    }
}
