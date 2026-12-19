package com.csu.loop.service.impl;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.CreditLevel;
import com.csu.loop.common.DonationStatus;
import com.csu.loop.common.OrderStatus;
import com.csu.loop.common.PageQuery;
import com.csu.loop.common.PageResult;
import com.csu.loop.common.ResultCode;
import com.csu.loop.common.Role;
import com.csu.loop.common.util.MaskUtil;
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
import com.csu.loop.service.ProfileService;
import com.csu.loop.vo.LoginUserVo;
import com.csu.loop.vo.ProfileVO;
import com.csu.loop.vo.UserRecordVO;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 个人中心与个人业务记录实现。
 *
 * <p>记录查询一律把当前用户 ID 作为 SQL 条件交给对应 Mapper，只对当前页结果
 * 补充展示所需的标题、社团名称等信息，不做“先查全部再过滤”。</p>
 */
@Service
public class ProfileServiceImpl implements ProfileService {

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final String TYPE_ITEM = "item";
    private static final String TYPE_ORDER = "order";
    private static final String TYPE_DONATION = "donation";
    private static final String TYPE_SKILL = "skill";

    private static final int AUTH_STATUS_REJECTED = 2;
    private static final int SKILL_STATUS_ACTIVE = 1;
    private static final int NICKNAME_MAX_LENGTH = 50;
    private static final int AVATAR_MAX_LENGTH = 255;
    private static final int CAMPUS_MAX_LENGTH = 30;
    private static final int PHONE_MAX_LENGTH = 20;

    /**
     * 头像只接受 http(s) 地址或以单个斜杠开头的站内路径，拒绝 javascript:、data: 等协议。
     */
    private static final Pattern AVATAR_PATTERN = Pattern.compile("^(https?://\\S+|/(?!/)\\S*)$");

    private final AuthService authService;
    private final UserMapper userMapper;
    private final ItemMapper itemMapper;
    private final OrderMapper orderMapper;
    private final DonationMapper donationMapper;
    private final SkillMapper skillMapper;

    public ProfileServiceImpl(AuthService authService, UserMapper userMapper, ItemMapper itemMapper,
                              OrderMapper orderMapper, DonationMapper donationMapper, SkillMapper skillMapper) {
        this.authService = authService;
        this.userMapper = userMapper;
        this.itemMapper = itemMapper;
        this.orderMapper = orderMapper;
        this.donationMapper = donationMapper;
        this.skillMapper = skillMapper;
    }

    @Override
    @Transactional(rollbackFor = Exception.class, readOnly = true)
    public ProfileVO profile(HttpSession session) {
        return toProfileVO(requireUser(session));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProfileVO updateProfile(HttpSession session, UpdateProfileRequest request) {
        User current = requireUser(session);
        if (request == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "请求体不能为空");
        }
        // 只读字段显式拒绝：即使传入值与数据库一致，也不允许通过资料接口提交。
        if (request.getStudentNo() != null) {
            throw new BusinessException(ResultCode.FORBIDDEN, "学号不允许修改");
        }
        if (request.getAuthStatus() != null) {
            throw new BusinessException(ResultCode.FORBIDDEN, "认证状态不允许修改");
        }
        if (!request.getExtraFields().isEmpty()) {
            throw new BusinessException(ResultCode.FORBIDDEN,
                    "不允许修改的字段：" + String.join("、", request.getExtraFields().keySet()));
        }

        User patch = new User();
        boolean hasUpdatableField = false;

        if (request.getNickname() != null) {
            String nickname = request.getNickname().trim();
            if (nickname.isEmpty()) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "昵称不能为空");
            }
            if (nickname.length() > NICKNAME_MAX_LENGTH) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "昵称不能超过 50 个字");
            }
            patch.setNickname(nickname);
            hasUpdatableField = true;
        }

        if (request.getCampus() != null) {
            String campus = request.getCampus().trim();
            if (campus.isEmpty()) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "校区不能为空");
            }
            if (campus.length() > CAMPUS_MAX_LENGTH) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "校区不能超过 30 个字");
            }
            patch.setCampus(campus);
            hasUpdatableField = true;
        }

        if (request.getAvatar() != null) {
            String avatar = request.getAvatar().trim();
            if (avatar.length() > AVATAR_MAX_LENGTH) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "头像地址不能超过 255 个字符");
            }
            if (!avatar.isEmpty() && !AVATAR_PATTERN.matcher(avatar).matches()) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "头像地址不合法，仅支持 http(s) 地址或站内路径");
            }
            // 空字符串表示清除头像，Mapper 的动态 SET 只跳过 null。
            patch.setAvatar(avatar);
            hasUpdatableField = true;
        }

        if (request.getPhone() != null) {
            String phone = request.getPhone().trim();
            if (phone.length() > PHONE_MAX_LENGTH) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "联系方式不能超过 20 个字符");
            }
            patch.setPhone(phone);
            hasUpdatableField = true;
        }

        if (!hasUpdatableField) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "没有可更新的资料字段");
        }

        patch.setId(current.getId());
        userMapper.updateProfile(patch);

        User updated = userMapper.selectById(current.getId());
        if (updated == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户不存在或未登录");
        }
        return toProfileVO(updated);
    }

    @Override
    @Transactional(rollbackFor = Exception.class, readOnly = true)
    public PageResult<UserRecordVO> records(HttpSession session, String type, PageQuery query) {
        User current = requireUser(session);
        String recordType = normalizeRecordType(type);
        PageQuery pageQuery = query == null ? new PageQuery() : query;
        int userId = current.getId();
        long total;
        List<UserRecordVO> list;

        switch (recordType) {
            case TYPE_ITEM:
                total = itemMapper.countByOwnerAndStatus(userId, null);
                list = toItemRecords(itemMapper.selectByOwnerAndStatus(
                        userId, null, pageQuery.getOffset(), pageQuery.getPageSize()));
                break;
            case TYPE_ORDER:
                total = orderMapper.countMine(userId, null);
                list = toOrderRecords(orderMapper.selectMine(
                        userId, null, pageQuery.getOffset(), pageQuery.getPageSize()), userId);
                break;
            case TYPE_DONATION:
                total = donationMapper.countByDonorId(userId);
                list = toDonationRecords(donationMapper.selectByDonorId(
                        userId, pageQuery.getOffset(), pageQuery.getPageSize()));
                break;
            case TYPE_SKILL:
                total = skillMapper.countByUserId(userId);
                list = toSkillRecords(skillMapper.selectByUserId(
                        userId, pageQuery.getOffset(), pageQuery.getPageSize()));
                break;
            default:
                throw new BusinessException(ResultCode.PARAM_ERROR,
                        "记录类型只支持 item、order、donation、skill");
        }

        return new PageResult<>(total, pageQuery.getPageNum(), pageQuery.getPageSize(), list);
    }

    /**
     * 校验会话、账号状态与用户存在性。
     */
    private User requireUser(HttpSession session) {
        LoginUserVo loginUser = authService.currentUser(session);
        User user = userMapper.selectById(loginUser.getId());
        if (user == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户不存在或未登录");
        }
        return user;
    }

    private String normalizeRecordType(String type) {
        if (type == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR,
                    "记录类型只支持 item、order、donation、skill");
        }
        String normalized = type.trim().toLowerCase(Locale.ROOT);
        if (TYPE_ITEM.equals(normalized) || TYPE_ORDER.equals(normalized)
                || TYPE_DONATION.equals(normalized) || TYPE_SKILL.equals(normalized)) {
            return normalized;
        }
        throw new BusinessException(ResultCode.PARAM_ERROR,
                "记录类型只支持 item、order、donation、skill");
    }

    private ProfileVO toProfileVO(User user) {
        ProfileVO vo = new ProfileVO();
        vo.setUserId(user.getId());
        vo.setAccount(user.getAccount());
        vo.setNickname(user.getNickname());
        vo.setAvatar(user.getAvatar());
        vo.setCampus(user.getCampus());
        vo.setPhone(user.getPhone());
        vo.setCollege(user.getCollege());
        vo.setRole(user.getRole());
        vo.setRoleLabel(roleLabel(user.getRole()));
        // 学号只以掩码形式离开服务端，绝不在响应中返回原文。
        vo.setStudentNo(user.getStudentNo() == null ? null : MaskUtil.account(user.getStudentNo()));
        vo.setAuthStatus(user.getAuthStatus());
        vo.setAuthStatusText(authStatusText(user.getAuthStatus()));

        int score = user.getCreditScore() == null ? 0 : user.getCreditScore();
        vo.setCreditScore(score);
        vo.setLevel(CreditLevel.fromScore(score).getLabel());
        vo.setCanPublish(CreditLevel.canPublish(score));
        vo.setPublishAllowed(CreditLevel.canPublish(score));
        vo.setPublishThreshold(CreditLevel.PUBLISH_MIN_SCORE);
        return vo;
    }

    private String roleLabel(String role) {
        if (Role.STUDENT.equals(role)) {
            return "学生";
        }
        if (Role.CLUB.equals(role)) {
            return "公益社团";
        }
        if (Role.ADMIN.equals(role)) {
            return "管理员";
        }
        return "用户";
    }

    private String authStatusText(Integer authStatus) {
        if (authStatus == null) {
            return "未知状态";
        }
        switch (authStatus) {
            case 0:
                return "未认证";
            case 1:
                return "已认证";
            case AUTH_STATUS_REJECTED:
                return "审核驳回";
            default:
                return "未知状态";
        }
    }

    /* ------------------------------------------------------------------
       四类记录到统一视图的映射
       ------------------------------------------------------------------ */

    private List<UserRecordVO> toItemRecords(List<Item> rows) {
        List<UserRecordVO> list = new ArrayList<>(rows.size());
        for (Item item : rows) {
            UserRecordVO vo = new UserRecordVO();
            vo.setType(TYPE_ITEM);
            vo.setId(item.getId());
            vo.setTitle(hasText(item.getTitle()) ? item.getTitle() : "闲置物品 #" + item.getId());
            vo.setSubtitle(hasText(item.getCampus()) ? item.getCampus() : "闲置流转");
            vo.setStatus(item.getStatus() == null ? null : String.valueOf(item.getStatus()));
            vo.setStatusText(itemStatusText(item.getStatus()));
            vo.setCreatedAt(formatTime(item.getCreatedAt()));
            vo.setCoverUrl(item.getCoverUrl());
            vo.setCampus(item.getCampus());
            list.add(vo);
        }
        return list;
    }

    private String itemStatusText(Integer status) {
        if (status == null) {
            return "未知";
        }
        switch (status) {
            case 0:
                return "待审核";
            case 1:
                return "在售";
            case 2:
                return "已锁定";
            case 3:
                return "已下架";
            case 4:
                return "已删除";
            default:
                return "未知";
        }
    }

    private List<UserRecordVO> toOrderRecords(List<Order> rows, int userId) {
        Set<Integer> itemIds = new HashSet<>();
        for (Order order : rows) {
            if (order.getMyItemId() != null) {
                itemIds.add(order.getMyItemId());
            }
            if (order.getTargetItemId() != null) {
                itemIds.add(order.getTargetItemId());
            }
        }
        Map<Integer, String> itemTitles = loadItemTitles(itemIds);

        List<UserRecordVO> list = new ArrayList<>(rows.size());
        for (Order order : rows) {
            UserRecordVO vo = new UserRecordVO();
            vo.setType(TYPE_ORDER);
            vo.setId(order.getId());
            String myItemTitle = itemTitles.get(order.getMyItemId());
            String targetItemTitle = itemTitles.get(order.getTargetItemId());
            vo.setMyItemTitle(myItemTitle);
            vo.setTargetItemTitle(targetItemTitle);

            String title;
            if (hasText(targetItemTitle)) {
                title = targetItemTitle;
            } else if (hasText(myItemTitle)) {
                title = myItemTitle;
            } else {
                title = "流转单 " + (hasText(order.getOrderNo()) ? order.getOrderNo() : "#" + order.getId());
            }
            vo.setTitle(title);

            boolean initiator = order.getInitiatorId() != null
                    && order.getInitiatorId().equals(userId);
            vo.setRole(initiator ? "initiator" : "receiver");
            vo.setOrderNo(order.getOrderNo());
            String orderNo = hasText(order.getOrderNo()) ? order.getOrderNo() : "流转单 #" + order.getId();
            vo.setSubtitle((initiator ? "我发起" : "我接收") + " · " + orderNo);
            vo.setStatus(order.getOrderStatus() == null ? null : String.valueOf(order.getOrderStatus()));
            vo.setStatusText(OrderStatus.text(order.getOrderStatus()));
            vo.setCreatedAt(formatTime(order.getCreatedAt()));
            list.add(vo);
        }
        return list;
    }

    private List<UserRecordVO> toDonationRecords(List<Donation> rows) {
        Set<Integer> itemIds = new HashSet<>();
        Set<Integer> clubIds = new HashSet<>();
        for (Donation donation : rows) {
            if (donation.getItemId() != null) {
                itemIds.add(donation.getItemId());
            }
            if (donation.getClubId() != null) {
                clubIds.add(donation.getClubId());
            }
        }
        Map<Integer, String> itemTitles = loadItemTitles(itemIds);
        Map<Integer, String> clubNames = loadClubNames(clubIds);

        List<UserRecordVO> list = new ArrayList<>(rows.size());
        for (Donation donation : rows) {
            UserRecordVO vo = new UserRecordVO();
            vo.setType(TYPE_DONATION);
            vo.setId(donation.getId());
            String itemTitle = itemTitles.get(donation.getItemId());
            if (hasText(itemTitle)) {
                vo.setTitle(itemTitle);
            } else if (donation.getItemId() != null) {
                vo.setTitle("捐赠物品 #" + donation.getItemId());
            } else {
                vo.setTitle("爱心捐赠");
            }
            String clubName = clubNames.get(donation.getClubId());
            vo.setClubName(clubName);
            vo.setSubtitle(hasText(clubName) ? "受赠社团：" + clubName : "公益捐赠");
            vo.setPurpose(donation.getPurpose());
            vo.setCredentialNo(donation.getCredentialNo());
            vo.setStatus(donation.getStatus() == null ? null : String.valueOf(donation.getStatus()));
            vo.setStatusText(DonationStatus.text(donation.getStatus()));
            vo.setCreatedAt(formatTime(donation.getCreatedAt()));
            list.add(vo);
        }
        return list;
    }

    private List<UserRecordVO> toSkillRecords(List<Skill> rows) {
        List<UserRecordVO> list = new ArrayList<>(rows.size());
        for (Skill skill : rows) {
            UserRecordVO vo = new UserRecordVO();
            vo.setType(TYPE_SKILL);
            vo.setId(skill.getId());
            String offerTags = skill.getOfferTags() == null ? null : skill.getOfferTags().trim();
            String needTags = skill.getNeedTags() == null ? null : skill.getNeedTags().trim();
            if (hasText(offerTags)) {
                vo.setTitle("可提供：" + offerTags);
                vo.setSubtitle(hasText(needTags) ? "期望：" + needTags : "暂未填写期望标签");
            } else if (hasText(needTags)) {
                vo.setTitle("期望：" + needTags);
                vo.setSubtitle("暂未填写可提供技能");
            } else {
                vo.setTitle("技能记录 #" + skill.getId());
                vo.setSubtitle("暂未填写技能标签");
            }
            vo.setOfferTags(skill.getOfferTags());
            vo.setNeedTags(skill.getNeedTags());
            vo.setChannels(skill.getChannels());
            vo.setStatus(skill.getStatus() == null ? null : String.valueOf(skill.getStatus()));
            vo.setStatusText(Integer.valueOf(SKILL_STATUS_ACTIVE).equals(skill.getStatus()) ? "展示中" : "已关闭");
            vo.setCreatedAt(formatTime(skill.getCreatedAt()));
            list.add(vo);
        }
        return list;
    }

    /**
     * 只按当前页订单涉及的物品 ID 批量补充标题。
     */
    private Map<Integer, String> loadItemTitles(Set<Integer> itemIds) {
        if (itemIds == null || itemIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Item> items = itemMapper.selectByIds(new ArrayList<>(itemIds));
        if (items == null || items.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Integer, String> titles = new HashMap<>();
        for (Item item : items) {
            if (item == null || item.getId() == null) {
                continue;
            }
            String title = hasText(item.getTitle()) ? item.getTitle() : "物品 #" + item.getId();
            titles.put(item.getId(), title);
        }
        return titles;
    }

    /**
     * 只按当前页捐赠记录涉及的社团用户 ID 批量补充社团名称。
     */
    private Map<Integer, String> loadClubNames(Set<Integer> clubIds) {
        if (clubIds == null || clubIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<User> clubs = userMapper.selectByIds(new ArrayList<>(clubIds));
        if (clubs == null || clubs.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Integer, String> names = new HashMap<>();
        for (User club : clubs) {
            if (club == null || club.getId() == null) {
                continue;
            }
            String name;
            if (hasText(club.getRealName())) {
                name = club.getRealName();
            } else if (hasText(club.getNickname())) {
                name = club.getNickname();
            } else {
                name = "公益社团 #" + club.getId();
            }
            names.put(club.getId(), name);
        }
        return names;
    }

    private String formatTime(LocalDateTime time) {
        return time == null ? null : TIME_FORMATTER.format(time);
    }

    private boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
