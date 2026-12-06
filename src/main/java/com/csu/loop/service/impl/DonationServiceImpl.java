package com.csu.loop.service.impl;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.DonationStatus;
import com.csu.loop.common.ItemStatus;
import com.csu.loop.common.PageQuery;
import com.csu.loop.common.PageResult;
import com.csu.loop.common.ResultCode;
import com.csu.loop.common.Role;
import com.csu.loop.common.SessionKeys;
import com.csu.loop.dto.DonationApplyRequest;
import com.csu.loop.dto.DonationReviewRequest;
import com.csu.loop.mapper.DonationMapper;
import com.csu.loop.mapper.ItemMapper;
import com.csu.loop.mapper.UserMapper;
import com.csu.loop.po.Donation;
import com.csu.loop.po.Item;
import com.csu.loop.po.User;
import com.csu.loop.service.DonationPdfService;
import com.csu.loop.service.DonationService;
import com.csu.loop.service.NotificationService;
import com.csu.loop.vo.DonationCredentialVO;
import com.csu.loop.vo.DonationVO;
import jakarta.servlet.http.HttpSession;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 捐赠申请与凭证业务实现。
 *
 * <p>关键约定：</p>
 * <ul>
 *   <li>凭证号唯一性由 t_donation 的 uk_credential_no 唯一索引保证，
 *       应用层遇到 {@link DuplicateKeyException} 时重试一次，二次失败报 60001；</li>
 *   <li>社团数据权限在本类校验（club_id 与记录不一致返回 60002），不依赖前端隐藏；</li>
 *   <li>审核通过/驳回均为条件更新（WHERE status=0），同一申请重复审核返回 40002，
 *       且不会生成第二个凭证号；</li>
 *   <li>凭证 PDF 在下载时按需渲染，渲染失败不影响已生效的审核结果。</li>
 * </ul>
 */
@Service
public class DonationServiceImpl implements DonationService {

    /** 凭证号前缀：CSU + yyyyMM，后接 6 位当月流水。 */
    private static final String CREDENTIAL_PREFIX = "CSU";
    private static final int CREDENTIAL_SEQ_LENGTH = 6;
    private static final int CREDENTIAL_MAX_SEQ = 999999;

    private static final DateTimeFormatter MONTH_FORMAT = DateTimeFormatter.ofPattern("yyyyMM");
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final DonationMapper donationMapper;
    private final ItemMapper itemMapper;
    private final UserMapper userMapper;
    private final NotificationService notificationService;
    private final DonationPdfService donationPdfService;

    public DonationServiceImpl(DonationMapper donationMapper,
                               ItemMapper itemMapper,
                               UserMapper userMapper,
                               NotificationService notificationService,
                               DonationPdfService donationPdfService) {
        this.donationMapper = donationMapper;
        this.itemMapper = itemMapper;
        this.userMapper = userMapper;
        this.notificationService = notificationService;
        this.donationPdfService = donationPdfService;
    }

    /* ==================== API-23 提交捐赠申请 ==================== */

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DonationVO apply(HttpSession session, DonationApplyRequest request) {
        Integer userId = requireUserId(session);
        if (request == null || request.getItemId() == null || request.getClubId() == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "请选择捐赠物品与接收社团");
        }

        Item item = itemMapper.selectById(request.getItemId());
        if (item == null || Integer.valueOf(1).equals(item.getIsDeleted())
                || ItemStatus.DELETED == item.getStatus()) {
            throw new BusinessException(ResultCode.ITEM_NOT_FOUND);
        }
        if (!userId.equals(item.getOwnerId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "只能捐赠本人发布的物品");
        }
        // 锁定/下架/待审等非在售状态统一按 30002 拒绝，不再用 30003（信用不足语义）。
        if (item.getStatus() == null || item.getStatus() != ItemStatus.ON_SALE) {
            throw new BusinessException(ResultCode.ITEM_STATUS_INVALID, "只有在售物品可以捐赠");
        }

        User club = userMapper.selectById(request.getClubId());
        if (club == null || !Role.CLUB.equals(club.getRole())
                || club.getStatus() == null || club.getStatus() != 1) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "接收社团不存在");
        }

        // 条件锁 1→2：与流转下单共用同一把锁，杜绝同一物品被重复捐赠或同时下单。
        if (itemMapper.updateStatus(item.getId(), ItemStatus.ON_SALE, ItemStatus.LOCKED) != 1) {
            throw new BusinessException(ResultCode.ITEM_LOCKED, "物品已被抢先，请稍后再试");
        }

        Donation donation = new Donation();
        donation.setDonorId(userId);
        donation.setItemId(item.getId());
        donation.setClubId(club.getId());
        donation.setStatus(DonationStatus.PENDING);
        donationMapper.insert(donation);

        Donation latest = donationMapper.selectById(donation.getId());
        return assemble(Collections.singletonList(latest)).get(0);
    }

    /* ==================== API-24 本社团待审核列表 ==================== */

    @Override
    public PageResult<DonationVO> listPending(HttpSession session, PageQuery query) {
        User clubUser = requireClubOperator(session);
        Integer clubId = operatorClubId(clubUser);

        PageQuery pageQuery = query == null ? new PageQuery(1, PageQuery.DEFAULT_PAGE_SIZE) : query;
        long total = donationMapper.countByClubAndStatus(clubId, DonationStatus.PENDING);
        if (total == 0) {
            return new PageResult<>(0, pageQuery.getPageNum(), pageQuery.getPageSize(), Collections.emptyList());
        }
        List<Donation> donations = donationMapper.selectByClubAndStatus(
                clubId, DonationStatus.PENDING, pageQuery.getOffset(), pageQuery.getPageSize());
        List<DonationVO> list = assemble(donations);
        return new PageResult<>(total, pageQuery.getPageNum(), pageQuery.getPageSize(), list);
    }

    /* ==================== API-25 社团审核 ==================== */

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DonationVO review(HttpSession session, Integer donationId, DonationReviewRequest request) {
        User clubUser = requireClubOperator(session);
        if (donationId == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "缺少捐赠申请编号");
        }
        Donation donation = donationMapper.selectById(donationId);
        if (donation == null) {
            throw new BusinessException(ResultCode.DONATION_NOT_FOUND);
        }

        // 社团数据权限：只能审核发给本社团的申请。
        Integer clubId = operatorClubId(clubUser);
        if (!clubId.equals(donation.getClubId())) {
            throw new BusinessException(ResultCode.DONATION_CLUB_MISMATCH);
        }
        // 状态闸口：只有待审核（0）可以申请流转，重复审核返回 40002。
        if (donation.getStatus() == null || donation.getStatus() != DonationStatus.PENDING) {
            throw new BusinessException(ResultCode.ORDER_STATUS_INVALID, "该申请已审核，请勿重复操作");
        }

        boolean approved = resolveApproved(request);
        if (approved) {
            approve(donation, normalizeText(request == null ? null : request.getPurpose(), "公益捐赠"));
        } else {
            reject(donation, normalizeText(request == null ? null : request.getRejectReason(), "不符合接收条件"));
        }

        Donation latest = donationMapper.selectById(donationId);
        return assemble(Collections.singletonList(latest)).get(0);
    }

    /**
     * 审核通过：条件更新状态、写入用途与凭证号，唯一索引冲突时重试一次。
     */
    private void approve(Donation donation, String purpose) {
        String credentialNo = null;
        for (int attempt = 0; attempt < 2; attempt++) {
            String candidate = nextCredentialNo();
            try {
                int rows = donationMapper.approve(donation.getId(), purpose, candidate);
                if (rows != 1) {
                    // 并发审核：另一社团管理员或重复请求已把状态改掉。
                    throw new BusinessException(ResultCode.ORDER_STATUS_INVALID, "该申请已审核，请勿重复操作");
                }
                credentialNo = candidate;
                break;
            } catch (DuplicateKeyException e) {
                // 只有 uk_credential_no 冲突才换号重试，其他唯一键冲突必须暴露。
                if (e.getMessage() == null || !e.getMessage().contains("uk_credential_no")) {
                    throw e;
                }
            }
        }
        if (credentialNo == null) {
            throw new BusinessException(ResultCode.DONATION_CREDENTIAL_CONFLICT, "凭证号生成冲突，请稍后重试");
        }

        // 审核通过 = 捐赠完成：物品从锁定(2)置为已下架(3)，与流转完成态保持一致。
        if (itemMapper.updateStatus(donation.getItemId(), ItemStatus.LOCKED, ItemStatus.OFF_SHELF) != 1) {
            throw new BusinessException(ResultCode.ITEM_STATUS_INVALID, "物品状态异常，无法完成捐赠");
        }

        Map<String, String> variables = new HashMap<>();
        variables.put("donationNo", credentialNo);
        variables.put("result", "通过");
        variables.put("credentialNo", credentialNo);
        notificationService.send(donation.getDonorId(), "DONATION_RESULT", credentialNo, variables);
    }

    /**
     * 审核驳回：条件更新状态、写入驳回原因，并把物品从锁定（2）解锁回在售（1）。
     */
    private void reject(Donation donation, String rejectReason) {
        int rows = donationMapper.reject(donation.getId(), rejectReason);
        if (rows != 1) {
            throw new BusinessException(ResultCode.ORDER_STATUS_INVALID, "该申请已审核，请勿重复操作");
        }
        if (itemMapper.updateStatus(donation.getItemId(), ItemStatus.LOCKED, ItemStatus.ON_SALE) != 1) {
            throw new BusinessException(ResultCode.ITEM_STATUS_INVALID, "物品状态异常，无法解锁");
        }

        Map<String, String> variables = new HashMap<>();
        variables.put("donationNo", "#" + donation.getId());
        variables.put("result", "驳回");
        variables.put("credentialNo", "无");
        notificationService.send(donation.getDonorId(), "DONATION_RESULT", "D" + donation.getId(), variables);
    }

    /**
     * 解析审核结论：approved 与 status(1/2) 兼容，皆空报参数错误，冲突同样报参数错误。
     */
    private boolean resolveApproved(DonationReviewRequest request) {
        Boolean approved = request == null ? null : request.getApproved();
        Integer status = request == null ? null : request.getStatus();
        if (approved != null) {
            if (status != null && status != DonationStatus.APPROVED && status != DonationStatus.REJECTED) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "审核结果只能是 1（通过）或 2（驳回）");
            }
            if (status != null && status == DonationStatus.APPROVED != approved) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "approved 与 status 不一致");
            }
            return approved;
        }
        if (status == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "请选择审核结果");
        }
        if (status == DonationStatus.APPROVED) {
            return true;
        }
        if (status == DonationStatus.REJECTED) {
            return false;
        }
        throw new BusinessException(ResultCode.PARAM_ERROR, "审核结果只能是 1（通过）或 2（驳回）");
    }

    /**
     * 生成下一个凭证号：CSU + yyyyMM + 6 位流水，按月重置。
     *
     * <p>SELECT ... FOR UPDATE 锁住当月最大号所在行，串行化并发取号；
     * 真正的唯一性仍由数据库唯一索引兜底。</p>
     */
    private String nextCredentialNo() {
        String prefix = CREDENTIAL_PREFIX + YearMonth.now().format(MONTH_FORMAT);
        String latest = donationMapper.selectLatestCredentialNo(prefix);
        int seq = 1;
        if (latest != null && latest.length() == prefix.length() + CREDENTIAL_SEQ_LENGTH) {
            String tail = latest.substring(prefix.length());
            if (tail.chars().allMatch(Character::isDigit)) {
                seq = Integer.parseInt(tail) + 1;
            }
        }
        if (seq > CREDENTIAL_MAX_SEQ) {
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "当月凭证号已用尽");
        }
        return prefix + String.format("%0" + CREDENTIAL_SEQ_LENGTH + "d", seq);
    }

    /* ==================== API-26 凭证查询与 PDF ==================== */

    @Override
    public DonationCredentialVO getCredential(HttpSession session, String credentialNo) {
        requireUserId(session);
        return loadCredential(credentialNo);
    }

    @Override
    public byte[] renderCredentialPdf(HttpSession session, String credentialNo) {
        requireUserId(session);
        DonationCredentialVO vo = loadCredential(credentialNo);
        try {
            return donationPdfService.renderCredential(vo);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "凭证生成失败，请稍后重新下载");
        }
    }

    /**
     * 按凭证号加载已通过的捐赠并组装脱敏凭证信息。
     */
    private DonationCredentialVO loadCredential(String credentialNo) {
        if (credentialNo == null || credentialNo.trim().isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "缺少凭证号");
        }
        Donation donation = donationMapper.selectByCredentialNo(credentialNo.trim());
        if (donation == null || donation.getStatus() == null
                || donation.getStatus() != DonationStatus.APPROVED) {
            throw new BusinessException(ResultCode.DONATION_NOT_FOUND, "凭证不存在或尚未生效");
        }

        User donor = userMapper.selectById(donation.getDonorId());
        User club = userMapper.selectById(donation.getClubId());
        Item item = itemMapper.selectById(donation.getItemId());

        DonationCredentialVO vo = new DonationCredentialVO();
        vo.setDonationId(donation.getId());
        vo.setCredentialNo(donation.getCredentialNo());
        vo.setDonorName(donor == null ? "已注销用户" : displayName(donor));
        // 只读凭证必须脱敏学号，不得回传完整值。
        vo.setDonorStudentNo(maskStudentNo(donor == null ? null : donor.getStudentNo()));
        vo.setItemId(donation.getItemId());
        vo.setItemTitle(item == null ? "物品已删除" : item.getTitle());
        vo.setReceiverId(donation.getClubId());
        vo.setReceiverName(club == null ? "已注销社团" : displayName(club));
        vo.setPurpose(donation.getPurpose());
        vo.setIssuedAt(donation.getUpdatedAt() == null ? null : donation.getUpdatedAt().format(TIME_FORMAT));
        return vo;
    }

    /**
     * 学号脱敏：长度>=7 保留前 4 后 2；长度>=3 保留首尾各 1；更短则全掩码。
     */
    static String maskStudentNo(String studentNo) {
        if (studentNo == null || studentNo.isEmpty()) {
            return null;
        }
        int len = studentNo.length();
        if (len >= 7) {
            StringBuilder masked = new StringBuilder(studentNo.substring(0, 4));
            for (int i = 4; i < len - 2; i++) {
                masked.append('*');
            }
            return masked.append(studentNo.substring(len - 2)).toString();
        }
        if (len >= 3) {
            StringBuilder masked = new StringBuilder(studentNo.substring(0, 1));
            for (int i = 1; i < len - 1; i++) {
                masked.append('*');
            }
            return masked.append(studentNo.substring(len - 1)).toString();
        }
        return "*".repeat(len);
    }

    /* ==================== VO 组装 ==================== */

    /**
     * 批量组装捐赠 VO：一次性取回物品与用户，避免 N+1 查询。
     */
    private List<DonationVO> assemble(List<Donation> donations) {
        if (donations == null || donations.isEmpty()) {
            return Collections.emptyList();
        }
        Set<Integer> itemIds = new HashSet<>();
        Set<Integer> userIds = new HashSet<>();
        for (Donation donation : donations) {
            if (donation.getItemId() != null) {
                itemIds.add(donation.getItemId());
            }
            if (donation.getDonorId() != null) {
                userIds.add(donation.getDonorId());
            }
            if (donation.getClubId() != null) {
                userIds.add(donation.getClubId());
            }
        }
        Map<Integer, Item> itemMap = itemIds.isEmpty() ? Collections.emptyMap()
                : itemMapper.selectByIds(new ArrayList<>(itemIds)).stream()
                        .collect(Collectors.toMap(Item::getId, Function.identity(), (a, b) -> a));
        Map<Integer, User> userMap = userIds.isEmpty() ? Collections.emptyMap()
                : userMapper.selectByIds(new ArrayList<>(userIds)).stream()
                        .collect(Collectors.toMap(User::getId, Function.identity(), (a, b) -> a));

        List<DonationVO> list = new ArrayList<>(donations.size());
        for (Donation donation : donations) {
            Item item = donation.getItemId() == null ? null : itemMap.get(donation.getItemId());
            User donor = donation.getDonorId() == null ? null : userMap.get(donation.getDonorId());
            User club = donation.getClubId() == null ? null : userMap.get(donation.getClubId());
            list.add(toVO(donation, item, donor == null ? null : displayName(donor),
                    club == null ? null : displayName(club)));
        }
        return list;
    }

    private DonationVO toVO(Donation donation, Item item, String donorName, String clubName) {
        DonationVO vo = new DonationVO();
        vo.setId(donation.getId());
        vo.setItemId(donation.getItemId());
        vo.setItemTitle(item == null ? null : item.getTitle());
        vo.setDonorId(donation.getDonorId());
        vo.setDonorName(donorName);
        vo.setClubId(donation.getClubId());
        vo.setClubName(clubName);
        vo.setPurpose(donation.getPurpose());
        vo.setStatus(donation.getStatus());
        vo.setStatusText(DonationStatus.text(donation.getStatus()));
        vo.setCredentialNo(donation.getCredentialNo());
        vo.setRejectReason(donation.getRejectReason());
        vo.setCreatedAt(donation.getCreatedAt() == null ? null : donation.getCreatedAt().format(TIME_FORMAT));
        vo.setUpdatedAt(donation.getUpdatedAt() == null ? null : donation.getUpdatedAt().format(TIME_FORMAT));
        return vo;
    }

    /* ==================== 会话与身份 ==================== */

    private Integer requireUserId(HttpSession session) {
        Object userId = session == null ? null : session.getAttribute(SessionKeys.USER_ID);
        if (!(userId instanceof Integer)) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        return (Integer) userId;
    }

    /**
     * 以数据库为准校验当前操作者是可用社团账号（前端隐藏不算权限控制）。
     */
    private User requireClubOperator(HttpSession session) {
        Integer userId = requireUserId(session);
        User user = userMapper.selectById(userId);
        if (user == null || !Role.CLUB.equals(user.getRole())
                || user.getStatus() == null || user.getStatus() != 1) {
            throw new BusinessException(ResultCode.FORBIDDEN, "只有社团账号可以执行该操作");
        }
        return user;
    }

    /**
     * 社团账号自身就是社团：club_id 为空时回退到用户主键。
     */
    private Integer operatorClubId(User clubUser) {
        return clubUser.getClubId() != null ? clubUser.getClubId() : clubUser.getId();
    }

    private String displayName(User user) {
        if (user == null) {
            return null;
        }
        if (user.getRealName() != null && !user.getRealName().trim().isEmpty()) {
            return user.getRealName();
        }
        if (user.getNickname() != null && !user.getNickname().trim().isEmpty()) {
            return user.getNickname();
        }
        return user.getAccount();
    }

    private String normalizeText(String text, String fallback) {
        String trimmed = text == null ? "" : text.trim();
        if (trimmed.isEmpty()) {
            return fallback;
        }
        if (trimmed.length() > 255) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "文本长度不能超过 255 字");
        }
        return trimmed;
    }
}
