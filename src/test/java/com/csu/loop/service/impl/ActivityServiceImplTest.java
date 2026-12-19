package com.csu.loop.service.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.PageQuery;
import com.csu.loop.common.PageResult;
import com.csu.loop.common.ResultCode;
import com.csu.loop.common.cache.RedisKeyBuilder;
import com.csu.loop.common.cache.RedisSafeTemplate;
import com.csu.loop.mapper.ActivityJoinMapper;
import com.csu.loop.mapper.ActivityMapper;
import com.csu.loop.po.Activity;
import com.csu.loop.po.ActivityJoin;
import com.csu.loop.service.ActivityJoinTxService;
import com.csu.loop.vo.ActivityDetailVO;
import com.csu.loop.vo.ActivityJoinVO;
import com.csu.loop.vo.ActivityVO;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Before;
import org.junit.Test;
import org.springframework.dao.DuplicateKeyException;

/**
 * 活动列表、详情、报名并发保护与到期清理的关键分支。
 */
public class ActivityServiceImplTest {

    private static final int ACTIVITY_ID = 7;
    private static final int USER_ID = 42;

    private FakeActivityMapper activityMapper;
    private FakeJoinMapper joinMapper;
    private FakeTxService txService;
    private FakeRedis redis;
    private ActivityServiceImpl service;
    private Activity activity;

    @Before
    public void setUp() {
        activity = activity(ACTIVITY_ID, 5, 1);
        activityMapper = new FakeActivityMapper(activity);
        joinMapper = new FakeJoinMapper();
        txService = new FakeTxService();
        redis = new FakeRedis();
        service = new ActivityServiceImpl(
                activityMapper, joinMapper, txService, redis);
    }

    @Test
    public void listComputesRemainingAndUnlimitedQuota() {
        Activity unlimited = activity(8, 0, 3);
        activityMapper.rows = Arrays.asList(activity, unlimited);
        activityMapper.total = 2;

        PageResult<ActivityVO> result = service.list(new PageQuery(2, 5), 1, 3, " 夜跑 ");

        assertEquals(2L, result.getTotal());
        assertEquals(2, result.getPageNum());
        assertEquals(5, result.getPageSize());
        assertEquals(2, result.getList().size());
        ActivityVO finite = result.getList().get(0);
        assertEquals(Integer.valueOf(4), finite.getRemaining());
        assertFalse(finite.getUnlimited());
        ActivityVO noLimit = result.getList().get(1);
        assertNull(noLimit.getRemaining());
        assertTrue(noLimit.getUnlimited());
        assertEquals("夜跑", activityMapper.lastKeyword);
        assertEquals(longValue(5L), activityMapper.lastOffset);
    }

    @Test
    public void detailDoesNotAttachUnrelatedFeedItems() {
        joinMapper.count = 1;

        ActivityDetailVO detail = service.detail(ACTIVITY_ID, USER_ID);

        assertTrue(detail.getHasJoined());
        assertTrue(detail.getItems().isEmpty());
    }

    @Test
    public void redisJoinConsumesOneSlotThenWritesDatabase() {
        ActivityJoinVO result = service.join(ACTIVITY_ID, USER_ID);

        assertTrue(result.getJoined());
        assertEquals(1, txService.calls);
        assertEquals(Long.valueOf(3L), redis.value(ACTIVITY_ID));
        assertEquals(0, joinMapper.inserts);
        assertEquals(0, redis.incrCalls);
    }

    @Test
    public void redisFullRestoresSlotAndDoesNotTouchDatabase() {
        redis.forceValue(ACTIVITY_ID, 0L);

        expectBusinessCode(ResultCode.ACTIVITY_FULL, () -> service.join(ACTIVITY_ID, USER_ID));

        assertEquals(0, txService.calls);
        assertEquals(Long.valueOf(0L), redis.value(ACTIVITY_ID));
        assertEquals(1, redis.incrCalls);
    }

    @Test
    public void redisPathDuplicateKeyRestoresSlotAndReturnsAlreadyJoined() {
        txService.throwDuplicate = true;

        BusinessException error = expectBusinessCode(
                ResultCode.ACTIVITY_ALREADY_JOINED, () -> service.join(ACTIVITY_ID, USER_ID));

        assertEquals(ACTIVITY_ALREADY_JOINED_CODE, error.getCode());
        assertEquals(1, txService.calls);
        assertEquals(Long.valueOf(4L), redis.value(ACTIVITY_ID));
        assertEquals(1, redis.incrCalls);
    }

    @Test
    public void redisPathDatabaseRejectionRestoresSlotAndReturnsFull() {
        txService.result = false;

        expectBusinessCode(ResultCode.ACTIVITY_FULL, () -> service.join(ACTIVITY_ID, USER_ID));

        assertEquals(1, txService.calls);
        assertEquals(Long.valueOf(4L), redis.value(ACTIVITY_ID));
        assertEquals(1, redis.incrCalls);
    }

    @Test
    public void redisUnavailableFallsBackToConditionalDatabaseUpdate() {
        redis.degraded = true;

        ActivityJoinVO result = service.join(ACTIVITY_ID, USER_ID);

        assertTrue(result.getJoined());
        assertEquals(1, txService.calls);
        assertEquals(0, redis.setIfAbsentCalls);
        assertNull(redis.value(ACTIVITY_ID));
    }

    @Test
    public void databaseFallbackDuplicateReturnsAlreadyJoined() {
        redis.degraded = true;
        txService.throwDuplicate = true;

        expectBusinessCode(ResultCode.ACTIVITY_ALREADY_JOINED, () -> service.join(ACTIVITY_ID, USER_ID));

        assertEquals(0, redis.setIfAbsentCalls);
        assertEquals(0, redis.incrCalls);
    }

    @Test
    public void unlimitedActivityNeverConsumesRedisSlot() {
        activity.setQuota(0);
        activity.setJoined(100);

        ActivityJoinVO result = service.join(ACTIVITY_ID, USER_ID);

        assertTrue(result.getJoined());
        assertEquals(1, txService.calls);
        assertEquals(0, redis.setIfAbsentCalls);
        assertEquals(0, redis.decrCalls);
    }

    @Test
    public void duplicatePrecheckReturnsAlreadyJoinedWithoutTouchingStorage() {
        joinMapper.count = 1;

        BusinessException error = expectBusinessCode(
                ResultCode.ACTIVITY_ALREADY_JOINED, () -> service.join(ACTIVITY_ID, USER_ID));

        assertEquals(90001, error.getCode());
        assertTrue(error.getResultCode() == ResultCode.ACTIVITY_ALREADY_JOINED);
        assertEquals(0, redis.setIfAbsentCalls);
        assertEquals(0, txService.calls);
    }

    @Test
    public void endedActivityRejectsBeforeCheckingQuotaOrDuplicate() {
        activity.setEndAt(LocalDateTime.now().minusMinutes(1));

        expectBusinessCode(ResultCode.ACTIVITY_ENDED, () -> service.join(ACTIVITY_ID, USER_ID));

        assertEquals(0, joinMapper.countCalls);
        assertEquals(0, redis.setIfAbsentCalls);
        assertEquals(0, txService.calls);
    }

    @Test
    public void cleanupWalksEveryBatchAndCleansEachQuotaKey() {
        for (int id = 1; id <= 201; id++) {
            activityMapper.endedIds.add(id);
        }

        int cleaned = service.cleanupEndedActivities();

        assertEquals(201, cleaned);
        assertEquals(201, activityMapper.markedIds.size());
        assertEquals(Arrays.asList(0, 200), activityMapper.endedAfterIds);
        assertEquals(201, redis.deletedKeys.size());
        assertEquals(RedisKeyBuilder.quota(201), redis.deletedKeys.get(200));
    }

    @Test
    public void cleanupStillMarksEndedWhenRedisIsUnavailable() {
        redis.degraded = true;
        activityMapper.endedIds.addAll(Arrays.asList(1, 2));

        int cleaned = service.cleanupEndedActivities();

        assertEquals(0, cleaned);
        assertEquals(Arrays.asList(1, 2), activityMapper.markedIds);
        assertEquals(0, redis.deletedKeys.size());
    }

    private static final int ACTIVITY_ALREADY_JOINED_CODE = 90001;

    private static BusinessException expectBusinessCode(ResultCode expected, Runnable action) {
        try {
            action.run();
            fail("expected BusinessException " + expected);
            return null;
        } catch (BusinessException exception) {
            assertTrue(exception.getResultCode() == expected);
            return exception;
        }
    }

    private static Activity activity(int id, int quota, int joined) {
        Activity activity = new Activity();
        activity.setId(id);
        activity.setTitle("校园" + id + "号活动");
        activity.setClubId(3);
        activity.setStartAt(LocalDateTime.now().plusHours(1));
        activity.setEndAt(LocalDateTime.now().plusDays(1));
        activity.setPlace("体育馆");
        activity.setQuota(quota);
        activity.setJoined(joined);
        activity.setStatus(1);
        activity.setCreatedAt(LocalDateTime.now());
        return activity;
    }

    private static long longValue(long value) {
        return value;
    }

    private static final class FakeActivityMapper implements ActivityMapper {
        private final Activity activity;
        private List<Activity> rows = Collections.emptyList();
        private long total;
        private Integer lastStatus;
        private Integer lastClubId;
        private String lastKeyword;
        private long lastOffset;
        private final List<Integer> endedIds = new ArrayList<>();
        private final List<Integer> endedAfterIds = new ArrayList<>();
        private final List<Integer> markedIds = new ArrayList<>();

        private FakeActivityMapper(Activity activity) {
            this.activity = activity;
        }

        @Override
        public Activity selectById(Integer id) {
            return activity.getId().equals(id) ? activity : null;
        }

        @Override
        public List<Activity> selectPage(Integer status, Integer clubId, String keyword,
                                         long offset, int pageSize) {
            lastStatus = status;
            lastClubId = clubId;
            lastKeyword = keyword;
            lastOffset = offset;
            return rows;
        }

        @Override
        public long countPage(Integer status, Integer clubId, String keyword) {
            return total;
        }

        @Override
        public int reserveQuota(Integer id) {
            throw new UnsupportedOperationException("数据库路径由事务服务测试");
        }

        @Override
        public int releaseQuota(Integer id) {
            return 0;
        }

        @Override
        public int markEnded(Integer id) {
            markedIds.add(id);
            return 1;
        }

        @Override
        public List<Integer> selectEndedIds(int afterId, int limit) {
            endedAfterIds.add(afterId);
            List<Integer> page = new ArrayList<>();
            for (Integer id : endedIds) {
                if (id > afterId && page.size() < limit) {
                    page.add(id);
                }
            }
            return page;
        }
    }

    private static final class FakeJoinMapper implements ActivityJoinMapper {
        private int count;
        private int countCalls;
        private int inserts;

        @Override
        public int insert(ActivityJoin record) {
            inserts++;
            return 1;
        }

        @Override
        public int countByActivityAndUser(Integer activityId, Integer userId) {
            countCalls++;
            return count;
        }
    }

    private static final class FakeTxService implements ActivityJoinTxService {
        private int calls;
        private boolean result = true;
        private boolean throwDuplicate;

        @Override
        public boolean joinByDatabase(Integer activityId, Integer userId) {
            calls++;
            if (throwDuplicate) {
                throw new DuplicateKeyException("uk_activity_user");
            }
            return result;
        }
    }

    private static final class FakeRedis extends RedisSafeTemplate {
        private final Map<Integer, Long> quota = new HashMap<>();
        private boolean degraded;
        private int setIfAbsentCalls;
        private int decrCalls;
        private int incrCalls;
        private final List<String> deletedKeys = new ArrayList<>();

        private FakeRedis() {
            super(null);
        }

        private void forceValue(int activityId, long value) {
            quota.put(activityId, value);
        }

        private Long value(int activityId) {
            return quota.get(activityId);
        }

        @Override
        public Boolean setIfAbsent(String key, String value, Duration ttl) {
            setIfAbsentCalls++;
            int activityId = Integer.parseInt(key.substring(key.lastIndexOf(':') + 1));
            if (quota.containsKey(activityId)) {
                return false;
            }
            quota.put(activityId, Long.parseLong(value));
            return true;
        }

        @Override
        public Long decr(String key, Duration ttl) {
            decrCalls++;
            int activityId = Integer.parseInt(key.substring(key.lastIndexOf(':') + 1));
            long next = quota.getOrDefault(activityId, 0L) - 1L;
            quota.put(activityId, next);
            return next;
        }

        @Override
        public Long incr(String key, Duration ttl) {
            incrCalls++;
            int activityId = Integer.parseInt(key.substring(key.lastIndexOf(':') + 1));
            long next = quota.getOrDefault(activityId, 0L) + 1L;
            quota.put(activityId, next);
            return next;
        }

        @Override
        public boolean delete(String key) {
            deletedKeys.add(key);
            int activityId = Integer.parseInt(key.substring(key.lastIndexOf(':') + 1));
            quota.remove(activityId);
            return true;
        }

        @Override
        public boolean isDegraded() {
            return degraded;
        }
    }

}
