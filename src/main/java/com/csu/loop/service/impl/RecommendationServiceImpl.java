package com.csu.loop.service.impl;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.ResultCode;
import com.csu.loop.common.SessionKeys;
import com.csu.loop.common.TradeMode;
import com.csu.loop.common.cache.RedisKeyBuilder;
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
import com.csu.loop.service.RecommendationService;
import com.csu.loop.vo.HomeRecommendationVO;
import com.csu.loop.vo.RecommendedItemVO;
import com.csu.loop.vo.TrackResultVO;
import jakarta.servlet.http.HttpSession;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 基于 Redis 标签权重召回候选，再融合权重与新鲜度排序生成首页推荐。
 */
@Service
public class RecommendationServiceImpl implements RecommendationService {

    private static final Log LOG = LogFactory.getLog(RecommendationServiceImpl.class);

    private static final int TOP_TAG_LIMIT = 5;
    private static final int RECALL_PER_TAG = 60;
    private static final int RESULT_LIMIT = 8;
    private static final int HOT_SCAN_LIMIT = 32;
    private static final double WEIGHT_FACTOR = 2.0D;
    private static final double FRESHNESS_FACTOR = 3.0D;
    private static final double FRESHNESS_HALF_LIFE_DAYS = 7.0D;
    private static final String DEFAULT_COVER = "/static/img/empty-box.svg";
    private static final String STRATEGY_PERSONALIZED = "personalized";
    private static final String STRATEGY_HOTLIST = "hotlist";
    private static final String LABEL_PERSONALIZED = "为你推荐";
    private static final String LABEL_HOTLIST = "当前为热门推荐";
    private static final String DEFAULT_CAMPUS = "本部";
    private static final DateTimeFormatter TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final RedisSafeTemplate redisSafeTemplate;
    private final RecommendationMapper recommendationMapper;
    private final ItemMapper itemMapper;
    private final CategoryMapper categoryMapper;
    private final UserMapper userMapper;

    public RecommendationServiceImpl(RedisSafeTemplate redisSafeTemplate,
                                     RecommendationMapper recommendationMapper,
                                     ItemMapper itemMapper,
                                     CategoryMapper categoryMapper,
                                     UserMapper userMapper) {
        this.redisSafeTemplate = redisSafeTemplate;
        this.recommendationMapper = recommendationMapper;
        this.itemMapper = itemMapper;
        this.categoryMapper = categoryMapper;
        this.userMapper = userMapper;
    }

    @Override
    public HomeRecommendationVO home(HttpSession session) {
        Integer userId = currentUserId(session);
        if (userId == null) {
            // 首页允许未登录浏览，匿名访客直接使用默认校区热门榜。
            return hotlist(DEFAULT_CAMPUS);
        }
        User user = userMapper.selectById(userId);
        String campus = user == null ? null : trimToNull(user.getCampus());
        try {
            HomeRecommendationVO personalized = personalized(userId, campus);
            if (personalized != null) {
                return personalized;
            }
        } catch (RuntimeException exception) {
            // 召回或 Redis 的任何运行时异常都不能阻断首页，统一回落热门榜。
            LOG.warn("Redis 推荐读取失败，首页降级为热门榜；userId=" + userId
                    + "，原因：" + exception.getClass().getSimpleName());
        }
        return hotlist(campus);
    }

    @Override
    public TrackResultVO track(HttpSession session, BehaviorTrackRequest request) {
        if (request == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "请求体不能为空");
        }
        if (request.getItemId() == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "itemId 不能为空");
        }
        Behavior behavior = resolveBehavior(request.getAction());
        Integer userId = requireUserId(session);
        Item item = itemMapper.selectById(request.getItemId());
        if (item == null || Integer.valueOf(1).equals(item.getIsDeleted())) {
            throw new BusinessException(ResultCode.ITEM_NOT_FOUND);
        }

        List<Category> tagCategories = resolveTagCategories(item.getCategoryId());
        List<String> tagMembers = new ArrayList<>();
        List<String> tagNames = new ArrayList<>();
        for (Category tagCategory : tagCategories) {
            String name = trimToNull(tagCategory.getCategoryName());
            if (tagCategory.getId() != null && name != null && !tagNames.contains(name)) {
                // ZSet 成员存分类主键，展示时再通过分类数据还原中文名。
                tagMembers.add(String.valueOf(tagCategory.getId()));
                tagNames.add(name);
            }
        }
        TrackResultVO result = new TrackResultVO();
        result.setItemId(item.getId());
        result.setAction(behavior.code);
        result.setActionLabel(behavior.label);
        result.setTagNames(tagNames);
        if (tagNames.isEmpty()) {
            result.setTracked(false);
            return result;
        }

        boolean allWritten = true;
        String key;
        try {
            key = RedisKeyBuilder.userTag(userId);
        } catch (RuntimeException exception) {
            LOG.warn("Redis 标签键生成失败，行为上报已降级；userId=" + userId
                    + "，原因：" + exception.getClass().getSimpleName());
            result.setTracked(false);
            return result;
        }
        for (String tagMember : tagMembers) {
            try {
                Double score = redisSafeTemplate.zincrby(
                        key, tagMember, behavior.weight, RedisKeyBuilder.TAG_USER_TTL);
                if (score == null) {
                    allWritten = false;
                    break;
                }
            } catch (RuntimeException exception) {
                LOG.warn("Redis 标签权重写入失败，行为上报已降级；userId=" + userId
                        + "，原因：" + exception.getClass().getSimpleName());
                allWritten = false;
                break;
            }
        }
        result.setTracked(allWritten);
        return result;
    }

    private HomeRecommendationVO personalized(Integer userId, String campus) {
        String key = RedisKeyBuilder.userTag(userId);
        Set<String> topTags = redisSafeTemplate.zrevrange(key, 0, TOP_TAG_LIMIT - 1L);
        if (topTags == null || topTags.isEmpty()) {
            return null;
        }

        Map<Integer, Double> weights = new LinkedHashMap<>();
        for (String member : topTags) {
            Integer tagId = parseTagId(member);
            if (tagId == null) {
                continue;
            }
            Double weight = redisSafeTemplate.zscore(key, member);
            if (weight != null && weight > 0D) {
                weights.put(tagId, weight);
            }
        }
        // 读取标签分值时只要出现 Redis 异常，就严格按降级策略回落热门榜，
        // 不能使用残缺的权重继续生成看似正常的个性化结果。
        if (redisSafeTemplate.isDegraded()) {
            return null;
        }
        if (weights.isEmpty()) {
            return null;
        }

        Map<Integer, RecommendationCandidate> candidates = new LinkedHashMap<>();
        for (Integer tagId : weights.keySet()) {
            List<RecommendationCandidate> recalled = recommendationMapper.selectCandidatesByTag(
                    campus, tagId, RECALL_PER_TAG);
            if (recalled == null) {
                continue;
            }
            for (RecommendationCandidate candidate : recalled) {
                if (candidate != null && candidate.getId() != null) {
                    candidates.putIfAbsent(candidate.getId(), candidate);
                }
            }
        }
        if (candidates.isEmpty()) {
            return null;
        }

        List<ScoredItem> scoredItems = new ArrayList<>();
        for (RecommendationCandidate candidate : candidates.values()) {
            List<Integer> matchedTagIds = new ArrayList<>();
            double weightScore = 0D;
            for (Map.Entry<Integer, Double> entry : weights.entrySet()) {
                if (matchesTag(candidate, entry.getKey())) {
                    matchedTagIds.add(entry.getKey());
                    weightScore += entry.getValue();
                }
            }
            if (matchedTagIds.isEmpty()) {
                continue;
            }
            double score = weightScore * WEIGHT_FACTOR + freshnessScore(candidate.getCreatedAt());
            RecommendedItemVO item = toVO(candidate, score, matchedTagIds, weights);
            scoredItems.add(new ScoredItem(item, candidate.getCreatedAt(), candidate.getId()));
        }
        if (scoredItems.isEmpty()) {
            return null;
        }
        scoredItems.sort(Comparator
                .comparingDouble((ScoredItem item) -> item.item.getScore()).reversed()
                .thenComparing(item -> item.createdAt,
                        Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(item -> item.id, Comparator.reverseOrder()));

        List<RecommendedItemVO> list = new ArrayList<>();
        for (ScoredItem scored : scoredItems) {
            if (list.size() >= RESULT_LIMIT) {
                break;
            }
            list.add(scored.item);
        }
        HomeRecommendationVO result = new HomeRecommendationVO();
        result.setStrategy(STRATEGY_PERSONALIZED);
        result.setStrategyLabel(LABEL_PERSONALIZED);
        result.setCampus(campus);
        result.setList(list);
        return result;
    }

    private HomeRecommendationVO hotlist(String campus) {
        List<RecommendedItemVO> list = new ArrayList<>();
        Set<Integer> included = new HashSet<>();

        if (campus != null && !redisSafeTemplate.isDegraded()) {
            try {
                Set<String> members = redisSafeTemplate.zrevrange(
                        RedisKeyBuilder.hot(campus), 0, HOT_SCAN_LIMIT - 1L);
                List<Integer> ids = new ArrayList<>();
                if (members != null) {
                    for (String member : members) {
                        Integer itemId = parseTagId(member);
                        if (itemId != null) {
                            ids.add(itemId);
                        }
                    }
                }
                if (!ids.isEmpty()) {
                    Map<Integer, RecommendationCandidate> byId = new HashMap<>();
                    List<RecommendationCandidate> candidates =
                            recommendationMapper.selectCandidatesByIds(campus, ids);
                    if (candidates != null) {
                        for (RecommendationCandidate candidate : candidates) {
                            if (candidate != null && candidate.getId() != null) {
                                byId.put(candidate.getId(), candidate);
                            }
                        }
                    }
                    for (Integer itemId : ids) {
                        RecommendationCandidate candidate = byId.get(itemId);
                        if (candidate != null && included.add(itemId)) {
                            list.add(toHotVO(candidate));
                        }
                        if (list.size() >= RESULT_LIMIT) {
                            break;
                        }
                    }
                }
            } catch (RuntimeException exception) {
                LOG.warn("Redis 校区热门榜读取失败，改用数据库热门榜；原因："
                        + exception.getClass().getSimpleName());
            }
        }

        if (list.size() < RESULT_LIMIT) {
            List<RecommendationCandidate> hotCandidates =
                    recommendationMapper.selectHotCandidates(campus, HOT_SCAN_LIMIT);
            if (hotCandidates != null) {
                for (RecommendationCandidate candidate : hotCandidates) {
                    if (candidate == null || candidate.getId() == null) {
                        continue;
                    }
                    if (included.add(candidate.getId())) {
                        list.add(toHotVO(candidate));
                    }
                    if (list.size() >= RESULT_LIMIT) {
                        break;
                    }
                }
            }
        }

        HomeRecommendationVO result = new HomeRecommendationVO();
        result.setStrategy(STRATEGY_HOTLIST);
        result.setStrategyLabel(LABEL_HOTLIST);
        result.setCampus(campus);
        result.setList(list);
        return result;
    }

    private RecommendedItemVO toHotVO(RecommendationCandidate candidate) {
        List<Integer> matched = new ArrayList<>();
        RecommendedItemVO vo = toVO(candidate,
                candidate.getViewCount() == null ? 0D : candidate.getViewCount().doubleValue(),
                matched, new LinkedHashMap<>());
        vo.setReason("本校区热门推荐");
        return vo;
    }

    private RecommendedItemVO toVO(RecommendationCandidate candidate, double score,
                                   List<Integer> matchedTagIds, Map<Integer, Double> weights) {
        RecommendedItemVO vo = new RecommendedItemVO();
        vo.setId(candidate.getId());
        vo.setTitle(candidate.getTitle());
        vo.setCoverUrl(trimToNull(candidate.getCoverUrl()) == null
                ? DEFAULT_COVER : candidate.getCoverUrl());
        vo.setPrice(candidate.getPrice());
        vo.setConditionLevel(candidate.getConditionLevel());
        vo.setTradeMode(candidate.getTradeMode());
        vo.setTradeModeLabel(tradeModeLabel(candidate.getTradeMode()));
        vo.setCampus(candidate.getCampus());
        vo.setCategoryId(candidate.getCategoryId());
        vo.setCategoryName(candidate.getCategoryName());
        vo.setOwnerId(candidate.getOwnerId());
        vo.setOwnerName(candidate.getOwnerName());
        vo.setCreatedAt(candidate.getCreatedAt() == null
                ? null : candidate.getCreatedAt().format(TIME_FORMATTER));
        vo.setScore(roundScore(score));

        Set<String> matchedNames = new LinkedHashSet<>();
        for (Integer tagId : matchedTagIds) {
            String name = tagName(candidate, tagId);
            if (name != null) {
                matchedNames.add(name);
            }
        }
        vo.setMatchedTagNames(new ArrayList<>(matchedNames));
        if (!matchedNames.isEmpty()) {
            List<String> names = new ArrayList<>(matchedNames);
            if (names.size() == 1) {
                vo.setReason("因为你关注「" + names.get(0) + "」");
            } else {
                vo.setReason("因为你常看「" + names.get(0) + "」「" + names.get(1) + "」");
            }
        } else {
            vo.setReason(LABEL_PERSONALIZED);
        }
        return vo;
    }

    private List<Category> resolveTagCategories(Integer categoryId) {
        List<Category> categories = new ArrayList<>();
        Set<Integer> visited = new HashSet<>();
        Integer currentId = categoryId;
        while (currentId != null && currentId > 0 && visited.add(currentId)) {
            Category category = categoryMapper.selectById(currentId);
            if (category == null) {
                break;
            }
            if (category.getId() != null) {
                categories.add(category);
            }
            currentId = category.getParentId();
        }
        return categories;
    }

    private boolean matchesTag(RecommendationCandidate candidate, Integer tagId) {
        return tagId != null && (tagId.equals(candidate.getCategoryId())
                || tagId.equals(candidate.getParentCategoryId()));
    }

    private String tagName(RecommendationCandidate candidate, Integer tagId) {
        if (tagId == null) {
            return null;
        }
        if (tagId.equals(candidate.getCategoryId())) {
            return trimToNull(candidate.getCategoryName());
        }
        if (tagId.equals(candidate.getParentCategoryId())) {
            String parentName = trimToNull(candidate.getParentCategoryName());
            if (parentName != null) {
                return parentName;
            }
        }
        Category category = categoryMapper.selectById(tagId);
        return category == null ? null : trimToNull(category.getCategoryName());
    }

    private double freshnessScore(LocalDateTime createdAt) {
        if (createdAt == null) {
            return 0D;
        }
        long hours = Duration.between(createdAt, LocalDateTime.now()).toHours();
        if (hours < 0) {
            hours = 0;
        }
        double ageDays = hours / 24.0D;
        return Math.pow(0.5D, ageDays / FRESHNESS_HALF_LIFE_DAYS) * FRESHNESS_FACTOR;
    }

    private static double roundScore(double score) {
        return Math.round(score * 10000D) / 10000D;
    }

    private String tradeModeLabel(String tradeMode) {
        if (TradeMode.EXCHANGE.equals(tradeMode)) {
            return "交换";
        }
        if (TradeMode.CONSIGN.equals(tradeMode)) {
            return "寄售";
        }
        return "其他";
    }

    private Behavior resolveBehavior(String rawAction) {
        if (rawAction == null || rawAction.trim().isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "action 不能为空");
        }
        String action = rawAction.trim().toLowerCase(Locale.ROOT);
        if ("view".equals(action) || "browse".equals(action)
                || "浏览".equals(action) || "1".equals(action)) {
            return new Behavior("view", "浏览", 1D);
        }
        if ("favorite".equals(action) || "fav".equals(action)
                || "collect".equals(action) || "收藏".equals(action) || "2".equals(action)) {
            return new Behavior("favorite", "收藏", 3D);
        }
        if ("publish".equals(action) || "发布".equals(action) || "3".equals(action)) {
            return new Behavior("publish", "发布", 5D);
        }
        throw new BusinessException(ResultCode.PARAM_ERROR,
                "action 仅支持 view、favorite、publish");
    }

    private Integer requireUserId(HttpSession session) {
        Integer userId = currentUserId(session);
        if (userId != null) {
            return userId;
        }
        throw new BusinessException(ResultCode.UNAUTHORIZED, "请先登录");
    }

    private Integer currentUserId(HttpSession session) {
        Object value = session == null ? null : session.getAttribute(SessionKeys.USER_ID);
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        return null;
    }

    private Integer parseTagId(String member) {
        if (member == null || member.trim().isEmpty()) {
            return null;
        }
        try {
            return Integer.valueOf(member.trim());
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static final class Behavior {
        private final String code;
        private final String label;
        private final double weight;

        private Behavior(String code, String label, double weight) {
            this.code = code;
            this.label = label;
            this.weight = weight;
        }
    }

    private static final class ScoredItem {
        private final RecommendedItemVO item;
        private final LocalDateTime createdAt;
        private final Integer id;

        private ScoredItem(RecommendedItemVO item, LocalDateTime createdAt, Integer id) {
            this.item = item;
            this.createdAt = createdAt;
            this.id = id;
        }
    }
}
