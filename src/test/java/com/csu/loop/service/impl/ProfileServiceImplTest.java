package com.csu.loop.service.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.DonationStatus;
import com.csu.loop.common.OrderStatus;
import com.csu.loop.common.PageQuery;
import com.csu.loop.common.PageResult;
import com.csu.loop.common.ResultCode;
import com.csu.loop.common.Role;
import com.csu.loop.dto.UpdateProfileRequest;
import com.csu.loop.mapper.DonationMapper;
import com.csu.loop.mapper.ItemMapper;
import com.csu.loop.mapper.OrderMapper;
import com.csu.loop.mapper.SkillMapper;
import com.csu.loop.mapper.UserMapper;
import com.csu.loop.po.Donation;
import com.csu.loop.po.Item;
import com.csu.loop.po.Order;
import com.csu.loop.po.Skill;
import com.csu.loop.po.User;
import com.csu.loop.service.AuthService;
import com.csu.loop.vo.LoginUserVo;
import com.csu.loop.vo.ProfileVO;
import com.csu.loop.vo.UserRecordVO;
import java.lang.reflect.Proxy;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.Test;

/**
 * 个人资料与四类业务记录：当前用户约束、可编辑字段白名单、学号掩码与统一分页结构。
 */
public class ProfileServiceImplTest {

    private static final int USER_ID = 2;
    private static final LocalDateTime RECORD_TIME = LocalDateTime.of(2026, 12, 6, 12, 30, 45);
    private static final String FORMATTED_TIME = "2026-12-06 12:30:45";

    @Test
    public void profileAggregatesNicknameAvatarCampusAuthAndCredit() {
        Backend backend = new Backend();
        backend.user.setAvatar("https://example.com/avatar.png");

        ProfileVO vo = backend.service().profile(null);

        assertEquals(Integer.valueOf(USER_ID), vo.getUserId());
        assertEquals("student01", vo.getAccount());
        assertEquals("张同学", vo.getNickname());
        assertEquals("https://example.com/avatar.png", vo.getAvatar());
        assertEquals("本部", vo.getCampus());
        assertEquals("计算机学院", vo.getCollege());
        assertEquals("学生", vo.getRoleLabel());
        assertEquals("2023**01", vo.getStudentNo());
        assertEquals(Integer.valueOf(1), vo.getAuthStatus());
        assertEquals("已认证", vo.getAuthStatusText());
        assertEquals(Integer.valueOf(100), vo.getCreditScore());
        assertEquals("优秀", vo.getLevel());
        assertTrue(vo.isCanPublish());
        assertTrue(vo.isPublishAllowed());
        assertEquals(Integer.valueOf(60), vo.getPublishThreshold());
    }

    @Test
    public void profileReflectsUncertifiedStateAndCreditScoreBoundary() {
        Backend backend = new Backend();
        backend.user.setAuthStatus(0);
        backend.user.setCreditScore(59);

        ProfileVO restricted = backend.service().profile(null);

        assertEquals("未认证", restricted.getAuthStatusText());
        assertEquals("受限", restricted.getLevel());
        assertFalse(restricted.isCanPublish());
        assertFalse(restricted.isPublishAllowed());

        backend.user.setCreditScore(60);
        ProfileVO normal = backend.service().profile(null);

        assertEquals("一般", normal.getLevel());
        assertTrue(normal.isCanPublish());
        assertTrue(normal.isPublishAllowed());
    }

    @Test
    public void updateRejectsStudentNoEvenWhenValueIsUnchanged() {
        Backend backend = new Backend();
        UpdateProfileRequest request = new UpdateProfileRequest();
        request.setNickname("新昵称");
        request.setStudentNo("20230001");

        BusinessException exception = assertThrows(BusinessException.class,
                () -> backend.service().updateProfile(null, request));

        assertEquals(ResultCode.FORBIDDEN.getCode(), exception.getCode());
        assertEquals("学号不允许修改", exception.getMessage());
        assertEquals(0, backend.updateCount);
        assertEquals("张同学", backend.user.getNickname());
    }

    @Test
    public void updateRejectsAuthStatusEvenWhenValueIsUnchanged() {
        Backend backend = new Backend();
        UpdateProfileRequest request = new UpdateProfileRequest();
        request.setNickname("新昵称");
        request.setAuthStatus(1);

        BusinessException exception = assertThrows(BusinessException.class,
                () -> backend.service().updateProfile(null, request));

        assertEquals(ResultCode.FORBIDDEN.getCode(), exception.getCode());
        assertEquals("认证状态不允许修改", exception.getMessage());
        assertEquals(0, backend.updateCount);
        assertEquals(Integer.valueOf(1), backend.user.getAuthStatus());
    }

    @Test
    public void updateRejectsAnyFieldOutsideTheAllowedWhitelist() {
        Backend backend = new Backend();
        UpdateProfileRequest request = new UpdateProfileRequest();
        request.setNickname("新昵称");
        request.putExtraField("role", Role.ADMIN);
        request.putExtraField("creditScore", 999);

        BusinessException exception = assertThrows(BusinessException.class,
                () -> backend.service().updateProfile(null, request));

        assertEquals(ResultCode.FORBIDDEN.getCode(), exception.getCode());
        assertTrue(exception.getMessage().contains("role"));
        assertTrue(exception.getMessage().contains("creditScore"));
        assertEquals(0, backend.updateCount);
        assertEquals(Role.STUDENT, backend.user.getRole());
    }

    @Test
    public void updateWritesOnlyAllowedFieldsAndAllowsClearingOptionalFields() {
        Backend backend = new Backend();
        UpdateProfileRequest request = new UpdateProfileRequest();
        request.setNickname(" 新昵称 ");
        request.setAvatar(" https://example.com/new.png ");
        request.setCampus(" 铁道校区 ");
        request.setPhone(" 13800000000 ");

        ProfileVO updated = backend.service().updateProfile(null, request);

        assertEquals(1, backend.updateCount);
        User patch = backend.lastPatch;
        assertEquals(Integer.valueOf(USER_ID), patch.getId());
        assertEquals("新昵称", patch.getNickname());
        assertEquals("https://example.com/new.png", patch.getAvatar());
        assertEquals("铁道校区", patch.getCampus());
        assertEquals("13800000000", patch.getPhone());
        assertNull(patch.getStudentNo());
        assertNull(patch.getAuthStatus());
        assertNull(patch.getRole());
        assertNull(patch.getCreditScore());
        assertNull(patch.getPassword());
        assertNull(patch.getAccount());

        assertEquals("新昵称", updated.getNickname());
        assertEquals("https://example.com/new.png", updated.getAvatar());
        assertEquals("铁道校区", updated.getCampus());
        assertEquals("13800000000", updated.getPhone());
        assertEquals("2023**01", updated.getStudentNo());
        assertEquals("20230001", backend.user.getStudentNo());

        UpdateProfileRequest clearRequest = new UpdateProfileRequest();
        clearRequest.setAvatar("");
        clearRequest.setPhone("");
        ProfileVO cleared = backend.service().updateProfile(null, clearRequest);

        assertEquals(2, backend.updateCount);
        assertEquals("", backend.lastPatch.getAvatar());
        assertEquals("", backend.lastPatch.getPhone());
        assertNull(backend.lastPatch.getNickname());
        assertEquals("", cleared.getAvatar());
        assertEquals("", cleared.getPhone());
        assertEquals("新昵称", cleared.getNickname());
        assertEquals("2023**01", cleared.getStudentNo());
    }

    @Test
    public void updateRejectsInvalidAllowedFieldValuesBeforeWriting() {
        Backend backend = new Backend();

        UpdateProfileRequest blankNickname = new UpdateProfileRequest();
        blankNickname.setNickname("   ");
        BusinessException nicknameError = assertThrows(BusinessException.class,
                () -> backend.service().updateProfile(null, blankNickname));
        assertEquals(ResultCode.PARAM_ERROR.getCode(), nicknameError.getCode());

        UpdateProfileRequest unsafeAvatar = new UpdateProfileRequest();
        unsafeAvatar.setAvatar("javascript:alert(1)");
        BusinessException avatarError = assertThrows(BusinessException.class,
                () -> backend.service().updateProfile(null, unsafeAvatar));
        assertEquals(ResultCode.PARAM_ERROR.getCode(), avatarError.getCode());

        BusinessException emptyBody = assertThrows(BusinessException.class,
                () -> backend.service().updateProfile(null, new UpdateProfileRequest()));
        assertEquals(ResultCode.PARAM_ERROR.getCode(), emptyBody.getCode());

        assertEquals(0, backend.updateCount);
    }

    @Test
    public void recordsForItemQueryCurrentUserWithPaginationAndMapCommonFields() {
        Backend backend = new Backend();
        backend.items = List.of(item(101, "台灯"));
        backend.itemDetails.put(101, item(101, "台灯"));

        PageResult<UserRecordVO> result = backend.service().records(null, "item", new PageQuery(2, 5));

        assertTrue(backend.calls.contains("item.selectByOwnerAndStatus(2,null,5,5)"));
        assertTrue(backend.calls.contains("item.countByOwnerAndStatus(2,null)"));
        assertEquals(1L, result.getTotal());
        assertEquals(2, result.getPageNum());
        assertEquals(5, result.getPageSize());
        assertEquals(1, result.getList().size());
        UserRecordVO vo = result.getList().get(0);
        assertEquals("item", vo.getType());
        assertEquals(Integer.valueOf(101), vo.getId());
        assertEquals("台灯", vo.getTitle());
        assertEquals("本部", vo.getSubtitle());
        assertEquals("1", vo.getStatus());
        assertEquals("在售", vo.getStatusText());
        assertEquals(FORMATTED_TIME, vo.getCreatedAt());
        assertEquals("/uploads/101.png", vo.getCoverUrl());
    }

    @Test
    public void recordsForOrderQueryCurrentUserAndEnrichOnlyCurrentPageItems() {
        Backend backend = new Backend();
        Order order = new Order();
        order.setId(31);
        order.setOrderNo("EX20261206000031");
        order.setInitiatorId(USER_ID);
        order.setReceiverId(9);
        order.setMyItemId(101);
        order.setTargetItemId(102);
        order.setOrderStatus(OrderStatus.CONFIRMED);
        order.setCreatedAt(RECORD_TIME);
        backend.orders = List.of(order);
        backend.itemDetails.put(101, item(101, "旧台灯"));
        backend.itemDetails.put(102, item(102, "二手教材"));
        backend.itemDetails.put(999, item(999, "不属于当前页的物品"));

        PageResult<UserRecordVO> result = backend.service().records(null, "order", new PageQuery(3, 4));

        assertTrue(backend.calls.contains("order.selectMine(2,null,8,4)"));
        assertTrue(backend.calls.contains("order.countMine(2,null)"));
        assertEquals(1L, result.getTotal());
        assertEquals(3, result.getPageNum());
        assertEquals(4, result.getPageSize());
        UserRecordVO vo = result.getList().get(0);
        assertEquals("order", vo.getType());
        assertEquals(Integer.valueOf(31), vo.getId());
        assertEquals("二手教材", vo.getTitle());
        assertEquals("我发起 · EX20261206000031", vo.getSubtitle());
        assertEquals("initiator", vo.getRole());
        assertEquals("EX20261206000031", vo.getOrderNo());
        assertEquals("旧台灯", vo.getMyItemTitle());
        assertEquals("二手教材", vo.getTargetItemTitle());
        assertEquals("1", vo.getStatus());
        assertEquals(OrderStatus.text(OrderStatus.CONFIRMED), vo.getStatusText());
        assertEquals(FORMATTED_TIME, vo.getCreatedAt());
        assertEquals(Set.of(101, 102), new HashSet<>(backend.itemLookupIds));
        assertFalse(backend.itemLookupIds.contains(999));
    }

    @Test
    public void recordsForDonationQueryCurrentUserAndEnrichOnlyCurrentPageRows() {
        Backend backend = new Backend();
        Donation donation = new Donation();
        donation.setId(41);
        donation.setDonorId(USER_ID);
        donation.setItemId(101);
        donation.setClubId(3);
        donation.setPurpose("爱心义卖");
        donation.setCredentialNo("CSU202612000041");
        donation.setStatus(DonationStatus.APPROVED);
        donation.setCreatedAt(RECORD_TIME);
        backend.donations = List.of(donation);
        backend.itemDetails.put(101, item(101, "台灯"));
        backend.itemDetails.put(999, item(999, "不属于当前页的物品"));
        backend.clubs.add(club(3, "爱心社"));
        backend.clubs.add(club(4, "绿源环保社"));

        PageResult<UserRecordVO> result = backend.service().records(null, "donation", new PageQuery(2, 10));

        assertTrue(backend.calls.contains("donation.selectByDonorId(2,10,10)"));
        assertTrue(backend.calls.contains("donation.countByDonorId(2)"));
        assertEquals(1L, result.getTotal());
        assertEquals(2, result.getPageNum());
        assertEquals(10, result.getPageSize());
        UserRecordVO vo = result.getList().get(0);
        assertEquals("donation", vo.getType());
        assertEquals(Integer.valueOf(41), vo.getId());
        assertEquals("台灯", vo.getTitle());
        assertEquals("受赠社团：爱心社", vo.getSubtitle());
        assertEquals("爱心社", vo.getClubName());
        assertEquals("爱心义卖", vo.getPurpose());
        assertEquals("CSU202612000041", vo.getCredentialNo());
        assertEquals("1", vo.getStatus());
        assertEquals(DonationStatus.text(DonationStatus.APPROVED), vo.getStatusText());
        assertEquals(FORMATTED_TIME, vo.getCreatedAt());
        assertEquals(Set.of(101), new HashSet<>(backend.itemLookupIds));
        assertEquals(Set.of(3), new HashSet<>(backend.userLookupIds));
    }

    @Test
    public void recordsForSkillQueryCurrentUserAndMapTags() {
        Backend backend = new Backend();
        Skill skill = new Skill();
        skill.setId(51);
        skill.setUserId(USER_ID);
        skill.setOfferTags("编程,英语");
        skill.setNeedTags("摄影");
        skill.setChannels("站内信,微信");
        skill.setStatus(1);
        skill.setCreatedAt(RECORD_TIME);
        backend.skills = List.of(skill);

        PageResult<UserRecordVO> result = backend.service().records(null, " skill ", new PageQuery(1, 5));

        assertTrue(backend.calls.contains("skill.selectByUserId(2,0,5)"));
        assertTrue(backend.calls.contains("skill.countByUserId(2)"));
        assertEquals(1L, result.getTotal());
        assertEquals(1, result.getPageNum());
        assertEquals(5, result.getPageSize());
        UserRecordVO vo = result.getList().get(0);
        assertEquals("skill", vo.getType());
        assertEquals(Integer.valueOf(51), vo.getId());
        assertEquals("可提供：编程,英语", vo.getTitle());
        assertEquals("期望：摄影", vo.getSubtitle());
        assertEquals("1", vo.getStatus());
        assertEquals("展示中", vo.getStatusText());
        assertEquals("编程,英语", vo.getOfferTags());
        assertEquals("摄影", vo.getNeedTags());
        assertEquals("站内信,微信", vo.getChannels());
        assertEquals(FORMATTED_TIME, vo.getCreatedAt());
    }

    @Test
    public void recordsRejectUnknownOrMissingTypeBeforeQueryingAnyMapper() {
        Backend backend = new Backend();
        ProfileServiceImpl service = backend.service();

        BusinessException unknown = assertThrows(BusinessException.class,
                () -> service.records(null, "all", new PageQuery()));
        assertEquals(ResultCode.PARAM_ERROR.getCode(), unknown.getCode());

        BusinessException missing = assertThrows(BusinessException.class,
                () -> service.records(null, null, new PageQuery()));
        assertEquals(ResultCode.PARAM_ERROR.getCode(), missing.getCode());

        assertTrue(backend.calls.isEmpty());
    }

    private static User sampleUser() {
        User user = new User();
        user.setId(USER_ID);
        user.setAccount("student01");
        user.setNickname("张同学");
        user.setPassword("hash");
        user.setRole(Role.STUDENT);
        user.setStudentNo("20230001");
        user.setCollege("计算机学院");
        user.setCampus("本部");
        user.setCreditScore(100);
        user.setAuthStatus(1);
        user.setStatus(1);
        return user;
    }

    private static Item item(int id, String title) {
        Item item = new Item();
        item.setId(id);
        item.setOwnerId(USER_ID);
        item.setTitle(title);
        item.setCampus("本部");
        item.setCoverUrl("/uploads/" + id + ".png");
        item.setStatus(1);
        item.setCreatedAt(RECORD_TIME);
        return item;
    }

    private static User club(int id, String name) {
        User club = new User();
        club.setId(id);
        club.setRealName(name);
        club.setNickname(name);
        club.setRole(Role.CLUB);
        return club;
    }

    private static <T> T proxy(Class<T> type, Map<String, Function<Object[], Object>> handlers) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
                (instance, method, args) -> {
                    if (method.getDeclaringClass() == Object.class) {
                        if ("toString".equals(method.getName())) {
                            return type.getSimpleName() + "Proxy";
                        }
                        if ("hashCode".equals(method.getName())) {
                            return System.identityHashCode(instance);
                        }
                        if ("equals".equals(method.getName())) {
                            return instance == args[0];
                        }
                    }
                    Function<Object[], Object> handler = handlers.get(method.getName());
                    if (handler == null) {
                        throw new UnsupportedOperationException(
                                "Unexpected call: " + type.getSimpleName() + "." + method.getName());
                    }
                    return handler.apply(args == null ? new Object[0] : args);
                }));
    }

    /**
     * 用动态代理模拟 Mapper 与登录态，记录实际传入的 SQL 参数，不访问数据库。
     */
    private static final class Backend {

        private User user = sampleUser();
        private List<Item> items = new ArrayList<>();
        private List<Order> orders = new ArrayList<>();
        private List<Donation> donations = new ArrayList<>();
        private List<Skill> skills = new ArrayList<>();
        private final Map<Integer, Item> itemDetails = new HashMap<>();
        private final List<User> clubs = new ArrayList<>();
        private final List<String> calls = new ArrayList<>();
        private List<Integer> itemLookupIds = new ArrayList<>();
        private List<Integer> userLookupIds = new ArrayList<>();
        private int updateCount;
        private User lastPatch;

        @SuppressWarnings("unchecked")
        private ProfileServiceImpl service() {
            Map<String, Function<Object[], Object>> authHandlers = new LinkedHashMap<>();
            authHandlers.put("currentUser", args -> new LoginUserVo(USER_ID, "student01", "张同学",
                    Role.STUDENT, 100, null));
            AuthService authService = proxy(AuthService.class, authHandlers);

            Map<String, Function<Object[], Object>> userHandlers = new LinkedHashMap<>();
            userHandlers.put("selectById", args -> user);
            userHandlers.put("updateProfile", args -> {
                lastPatch = (User) args[0];
                updateCount++;
                applyPatch(lastPatch);
                return 1;
            });
            userHandlers.put("selectByIds", args -> {
                userLookupIds = new ArrayList<>((List<Integer>) args[0]);
                record("user", "selectByIds", args);
                List<User> found = new ArrayList<>();
                for (Integer id : userLookupIds) {
                    for (User club : clubs) {
                        if (club.getId().equals(id)) {
                            found.add(club);
                        }
                    }
                }
                return found;
            });
            UserMapper userMapper = proxy(UserMapper.class, userHandlers);

            Map<String, Function<Object[], Object>> itemHandlers = new LinkedHashMap<>();
            itemHandlers.put("selectByOwnerAndStatus", args -> {
                record("item", "selectByOwnerAndStatus", args);
                return items;
            });
            itemHandlers.put("countByOwnerAndStatus", args -> {
                record("item", "countByOwnerAndStatus", args);
                return (long) items.size();
            });
            itemHandlers.put("selectByIds", args -> {
                itemLookupIds = new ArrayList<>((List<Integer>) args[0]);
                record("item", "selectByIds", args);
                List<Item> found = new ArrayList<>();
                for (Integer id : itemLookupIds) {
                    if (itemDetails.containsKey(id)) {
                        found.add(itemDetails.get(id));
                    }
                }
                return found;
            });
            ItemMapper itemMapper = proxy(ItemMapper.class, itemHandlers);

            Map<String, Function<Object[], Object>> orderHandlers = new LinkedHashMap<>();
            orderHandlers.put("selectMine", args -> {
                record("order", "selectMine", args);
                return orders;
            });
            orderHandlers.put("countMine", args -> {
                record("order", "countMine", args);
                return (long) orders.size();
            });
            OrderMapper orderMapper = proxy(OrderMapper.class, orderHandlers);

            Map<String, Function<Object[], Object>> donationHandlers = new LinkedHashMap<>();
            donationHandlers.put("selectByDonorId", args -> {
                record("donation", "selectByDonorId", args);
                return donations;
            });
            donationHandlers.put("countByDonorId", args -> {
                record("donation", "countByDonorId", args);
                return (long) donations.size();
            });
            DonationMapper donationMapper = proxy(DonationMapper.class, donationHandlers);

            Map<String, Function<Object[], Object>> skillHandlers = new LinkedHashMap<>();
            skillHandlers.put("selectByUserId", args -> {
                record("skill", "selectByUserId", args);
                return skills;
            });
            skillHandlers.put("countByUserId", args -> {
                record("skill", "countByUserId", args);
                return (long) skills.size();
            });
            SkillMapper skillMapper = proxy(SkillMapper.class, skillHandlers);

            return new ProfileServiceImpl(authService, userMapper, itemMapper, orderMapper, donationMapper,
                    skillMapper);
        }

        private void applyPatch(User patch) {
            if (patch.getNickname() != null) {
                user.setNickname(patch.getNickname());
            }
            if (patch.getAvatar() != null) {
                user.setAvatar(patch.getAvatar());
            }
            if (patch.getCampus() != null) {
                user.setCampus(patch.getCampus());
            }
            if (patch.getPhone() != null) {
                user.setPhone(patch.getPhone());
            }
        }

        private void record(String mapper, String method, Object[] args) {
            String arguments = java.util.Arrays.stream(args == null ? new Object[0] : args)
                    .map(String::valueOf)
                    .collect(Collectors.joining(","));
            calls.add(mapper + "." + method + "(" + arguments + ")");
        }
    }
}
