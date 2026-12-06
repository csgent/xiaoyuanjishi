package com.csu.loop.service.impl;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.PageQuery;
import com.csu.loop.common.PageResult;
import com.csu.loop.common.ResultCode;
import com.csu.loop.common.SensitiveWords;
import com.csu.loop.common.SessionKeys;
import com.csu.loop.dto.SkillInviteRequest;
import com.csu.loop.dto.SkillPublishRequest;
import com.csu.loop.mapper.MessageMapper;
import com.csu.loop.mapper.OperLogMapper;
import com.csu.loop.mapper.SkillMapper;
import com.csu.loop.mapper.UserMapper;
import com.csu.loop.po.Message;
import com.csu.loop.po.OperLog;
import com.csu.loop.po.Skill;
import com.csu.loop.po.User;
import com.csu.loop.service.SkillService;
import com.csu.loop.vo.SkillCardVO;
import com.csu.loop.vo.SkillDetailVO;
import jakarta.servlet.http.HttpSession;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 技能交换服务实现（API-15/16/17/18）。
 *
 * <p>技能交换不生成流转单、不涉及核销与金额，也不改动 t_item/t_order。
 * 匹配度只在查询时按「我可提供 ∩ 对方期望」「我期望 ∩ 对方可提供」实时
 * 计算（双向 2、单向 1、无 0），不落库，标签一改立即生效。邀约记录写入
 * t_oper_log（oper_type=SKILL_INVITE），站内通知写入 t_message。</p>
 */
@Service
public class SkillServiceImpl implements SkillService {

    private static final int TAG_GROUP_MAX = 8;
    private static final int TAG_MAX_LENGTH = 20;
    private static final int CHANNEL_GROUP_MAX = 4;
    private static final int CHANNELS_MAX_LENGTH = 100;
    private static final int INVITE_MESSAGE_MAX_LENGTH = 200;
    private static final int CONTENT_MAX_LENGTH = 500;
    private static final int OPER_DESC_MAX_LENGTH = 255;

    private static final int MATCH_NONE = 0;
    private static final int MATCH_ONE_WAY = 1;
    private static final int MATCH_MUTUAL = 2;
    private static final String LABEL_MUTUAL = "双向匹配";
    private static final String LABEL_ONE_WAY = "单向匹配";

    private static final int STATUS_ACTIVE = 1;
    private static final String OPER_TYPE_SKILL_INVITE = "SKILL_INVITE";
    private static final String TEMPLATE_SKILL_INVITE = "SKILL_INVITE";
    private static final String DEFAULT_INVITE_TEMPLATE =
            "{inviter}邀请您互换技能：TA可提供 {offerTags}。附言：{message}";
    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final SkillMapper skillMapper;
    private final UserMapper userMapper;
    private final MessageMapper messageMapper;
    private final OperLogMapper operLogMapper;

    public SkillServiceImpl(SkillMapper skillMapper, UserMapper userMapper,
                            MessageMapper messageMapper, OperLogMapper operLogMapper) {
        this.skillMapper = skillMapper;
        this.userMapper = userMapper;
        this.messageMapper = messageMapper;
        this.operLogMapper = operLogMapper;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Integer publish(HttpSession session, SkillPublishRequest request) {
        Integer userId = requireUserId(session);
        if (request == null) {
            throw param("请求体不能为空");
        }
        List<String> offerTags = normalizeTags(request.getOfferTags(), "可提供技能");
        List<String> needTags = normalizeTags(request.getNeedTags(), "期望技能");
        if (offerTags.isEmpty() && needTags.isEmpty()) {
            throw param("可提供技能与期望技能不能同时为空");
        }
        List<String> channels = normalizeChannels(request.getChannels());

        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "账号不存在");
        }

        Skill skill = new Skill();
        skill.setUserId(userId);
        skill.setOfferTags(joinTags(offerTags));
        skill.setNeedTags(joinTags(needTags));
        skill.setChannels(joinTags(channels));
        skill.setStatus(STATUS_ACTIVE);
        skillMapper.insert(skill);
        if (skill.getId() == null) {
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "技能发布失败");
        }
        return skill.getId();
    }

    @Override
    public PageResult<SkillCardVO> hall(HttpSession session, int pageNum, int pageSize) {
        Integer userId = requireUserId(session);
        PageQuery query = new PageQuery(pageNum, pageSize);

        List<Skill> mySkills = skillMapper.selectActiveByUser(userId);
        Set<String> myOffer = unionTags(mySkills, true);
        Set<String> myNeed = unionTags(mySkills, false);

        long total = skillMapper.countHall(userId);
        if (total <= 0) {
            return new PageResult<>(0, query.getPageNum(), query.getPageSize(),
                    Collections.emptyList());
        }
        List<Skill> rows = skillMapper.selectHallPage(userId,
                new ArrayList<>(myOffer), new ArrayList<>(myNeed),
                (int) query.getOffset(), query.getPageSize());

        Map<Integer, String> names = publisherNames(rows);
        List<SkillCardVO> list = new ArrayList<>(rows.size());
        for (Skill skill : rows) {
            SkillCardVO vo = new SkillCardVO();
            vo.setId(skill.getId());
            vo.setPublisherId(skill.getUserId());
            vo.setPublisherName(names.get(skill.getUserId()));
            vo.setOfferTags(splitTags(skill.getOfferTags()));
            vo.setNeedTags(splitTags(skill.getNeedTags()));
            vo.setChannels(splitTags(skill.getChannels()));
            int level = computeMatchLevel(myOffer, myNeed, skill);
            vo.setMatchLevel(level);
            vo.setMatchLabel(labelOf(level));
            vo.setCreatedAt(formatTime(skill.getCreatedAt()));
            list.add(vo);
        }
        return new PageResult<>(total, query.getPageNum(), query.getPageSize(), list);
    }

    @Override
    public SkillDetailVO detail(HttpSession session, Integer id) {
        Integer userId = requireUserId(session);
        if (id == null) {
            throw param("技能 id 不能为空");
        }
        Skill skill = requireActiveSkill(id);
        User publisher = userMapper.selectById(skill.getUserId());
        if (publisher == null) {
            throw new BusinessException(ResultCode.SKILL_NOT_FOUND, "发布人不存在");
        }

        SkillDetailVO vo = new SkillDetailVO();
        vo.setId(skill.getId());
        vo.setPublisherId(skill.getUserId());
        vo.setPublisherName(displayName(publisher));
        vo.setOfferTags(splitTags(skill.getOfferTags()));
        vo.setNeedTags(splitTags(skill.getNeedTags()));
        vo.setChannels(splitTags(skill.getChannels()));
        vo.setCreatedAt(formatTime(skill.getCreatedAt()));
        if (userId.equals(skill.getUserId())) {
            vo.setMatchLevel(MATCH_NONE);
            vo.setMatchLabel(null);
            vo.setCanInvite(false);
        } else {
            List<Skill> mySkills = skillMapper.selectActiveByUser(userId);
            Set<String> myOffer = unionTags(mySkills, true);
            Set<String> myNeed = unionTags(mySkills, false);
            int level = computeMatchLevel(myOffer, myNeed, skill);
            vo.setMatchLevel(level);
            vo.setMatchLabel(labelOf(level));
            vo.setCanInvite(!myOffer.isEmpty());
        }
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void invite(HttpSession session, Integer id, SkillInviteRequest request) {
        Integer userId = requireUserId(session);
        if (id == null) {
            throw param("技能 id 不能为空");
        }
        Skill skill = requireActiveSkill(id);
        if (userId.equals(skill.getUserId())) {
            throw new BusinessException(ResultCode.SKILL_SELF_INVITE);
        }

        User invitee = userMapper.selectById(skill.getUserId());
        if (invitee == null) {
            throw new BusinessException(ResultCode.SKILL_NOT_FOUND, "发布人不存在");
        }
        if (invitee.getStatus() == null || invitee.getStatus() != STATUS_ACTIVE) {
            throw param("对方账号已停用");
        }
        User inviter = userMapper.selectById(userId);
        if (inviter == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "账号不存在");
        }

        List<Skill> mySkills = skillMapper.selectActiveByUser(userId);
        Set<String> myOffer = unionTags(mySkills, true);
        if (myOffer.isEmpty()) {
            throw new BusinessException(ResultCode.SKILL_NO_OFFER);
        }
        Set<String> myNeed = unionTags(mySkills, false);
        int matchLevel = computeMatchLevel(myOffer, myNeed, skill);

        String message = request == null || request.getMessage() == null
                ? "" : request.getMessage().trim();
        if (message.length() > INVITE_MESSAGE_MAX_LENGTH) {
            throw param("附言不能超过" + INVITE_MESSAGE_MAX_LENGTH + "字");
        }
        if (SensitiveWords.containsSensitive(message)) {
            throw param("附言不能包含敏感词");
        }

        insertOperLog(inviter, invitee, skill, matchLevel, message);
        insertInviteMessage(inviter, invitee, skill, myOffer, message);
    }

    /**
     * 邀约记录：写入 t_oper_log 留痕（受 15 张表上限约束，不单独建邀约表）。
     */
    private void insertOperLog(User inviter, User invitee, Skill skill,
                               int matchLevel, String message) {
        OperLog log = new OperLog();
        log.setUserId(inviter.getId());
        log.setUserName(inviter.getAccount());
        log.setRole(inviter.getRole());
        log.setOperType(OPER_TYPE_SKILL_INVITE);
        String desc = "技能互换邀约 skillId=" + skill.getId()
                + " 接收人=" + invitee.getAccount()
                + " 匹配度=" + matchLevel;
        if (!message.isEmpty()) {
            desc = desc + " 附言=" + message;
        }
        log.setOperDesc(limitLength(desc, OPER_DESC_MAX_LENGTH));
        log.setClientIp(null);
        operLogMapper.insert(log);
    }

    /**
     * 站内通知：按 SKILL_INVITE 模板渲染后写入接收人的 t_message。
     */
    private void insertInviteMessage(User inviter, User invitee, Skill skill,
                                     Set<String> myOffer, String message) {
        Message template = messageMapper.selectTemplateByCode(TEMPLATE_SKILL_INVITE);
        String pattern = template == null || template.getContent() == null
                || template.getContent().trim().isEmpty()
                ? DEFAULT_INVITE_TEMPLATE : template.getContent();
        String content = pattern
                .replace("{inviter}", displayName(inviter))
                .replace("{offerTags}", String.join("、", myOffer))
                .replace("{message}", message.isEmpty() ? "无" : message);

        Message notify = new Message();
        notify.setUserId(invitee.getId());
        notify.setTemplateCode(TEMPLATE_SKILL_INVITE);
        notify.setContent(limitLength(content, CONTENT_MAX_LENGTH));
        notify.setBizNo("SKILL-" + skill.getId());
        notify.setIsRead(0);
        messageMapper.insert(notify);
    }

    private Skill requireActiveSkill(Integer id) {
        Skill skill = skillMapper.selectById(id);
        if (skill == null || skill.getStatus() == null || skill.getStatus() != STATUS_ACTIVE) {
            throw new BusinessException(ResultCode.SKILL_NOT_FOUND);
        }
        return skill;
    }

    /**
     * 匹配度：我可提供 ∩ 对方期望（正向）与 我期望 ∩ 对方可提供（反向），
     * 双向命中为 2，单向为 1，均无为 0。
     */
    private int computeMatchLevel(Set<String> myOffer, Set<String> myNeed, Skill skill) {
        boolean forward = intersects(myOffer, splitTags(skill.getNeedTags()));
        boolean reverse = intersects(myNeed, splitTags(skill.getOfferTags()));
        if (forward && reverse) {
            return MATCH_MUTUAL;
        }
        if (forward || reverse) {
            return MATCH_ONE_WAY;
        }
        return MATCH_NONE;
    }

    private boolean intersects(Set<String> myTags, List<String> otherTags) {
        if (myTags.isEmpty() || otherTags.isEmpty()) {
            return false;
        }
        Set<String> lowerMine = new HashSet<>();
        for (String tag : myTags) {
            lowerMine.add(tag.toLowerCase());
        }
        for (String tag : otherTags) {
            if (lowerMine.contains(tag.toLowerCase())) {
                return true;
            }
        }
        return false;
    }

    /**
     * 汇总当前用户全部有效技能的标签并集（offer=true 取可提供，false 取期望）。
     */
    private Set<String> unionTags(List<Skill> skills, boolean offer) {
        Set<String> tags = new LinkedHashSet<>();
        for (Skill skill : skills) {
            tags.addAll(splitTags(offer ? skill.getOfferTags() : skill.getNeedTags()));
        }
        return tags;
    }

    private Map<Integer, String> publisherNames(List<Skill> skills) {
        Map<Integer, String> names = new HashMap<>();
        if (skills.isEmpty()) {
            return names;
        }
        Set<Integer> ids = new LinkedHashSet<>();
        for (Skill skill : skills) {
            ids.add(skill.getUserId());
        }
        List<User> users = userMapper.selectByIds(new ArrayList<>(ids));
        for (User user : users) {
            names.put(user.getId(), displayName(user));
        }
        return names;
    }

    /**
     * 标签规范化：中英文逗号分隔、trim、去重、单标签限长、过滤敏感词、
     * 去重后单组不超过 8 个。
     */
    private List<String> normalizeTags(String raw, String fieldName) {
        Set<String> tags = new LinkedHashSet<>();
        if (raw == null || raw.trim().isEmpty()) {
            return new ArrayList<>(tags);
        }
        for (String part : raw.split("[,，]")) {
            String tag = part.trim();
            if (tag.isEmpty()) {
                continue;
            }
            if (tag.length() > TAG_MAX_LENGTH) {
                throw param(fieldName + "单个标签不能超过" + TAG_MAX_LENGTH + "字");
            }
            if (SensitiveWords.containsSensitive(tag)) {
                continue;
            }
            tags.add(tag);
        }
        if (tags.size() > TAG_GROUP_MAX) {
            throw param(fieldName + "最多" + TAG_GROUP_MAX + "个标签");
        }
        return new ArrayList<>(tags);
    }

    /**
     * 联系渠道规范化：最多 4 项、每项限长、过滤敏感词，拼接后总长不超过列宽。
     */
    private List<String> normalizeChannels(String raw) {
        Set<String> channels = new LinkedHashSet<>();
        if (raw == null || raw.trim().isEmpty()) {
            return new ArrayList<>(channels);
        }
        for (String part : raw.split("[,，]")) {
            String channel = part.trim();
            if (channel.isEmpty()) {
                continue;
            }
            if (channel.length() > TAG_MAX_LENGTH) {
                throw param("联系渠道单项不能超过" + TAG_MAX_LENGTH + "字");
            }
            if (SensitiveWords.containsSensitive(channel)) {
                continue;
            }
            channels.add(channel);
        }
        if (channels.size() > CHANNEL_GROUP_MAX) {
            throw param("联系渠道最多" + CHANNEL_GROUP_MAX + "项");
        }
        if (String.join(",", channels).length() > CHANNELS_MAX_LENGTH) {
            throw param("联系渠道总长度不能超过" + CHANNELS_MAX_LENGTH + "字");
        }
        return new ArrayList<>(channels);
    }

    private String joinTags(List<String> tags) {
        return tags.isEmpty() ? null : String.join(",", tags);
    }

    private List<String> splitTags(String raw) {
        List<String> tags = new ArrayList<>();
        if (raw == null || raw.trim().isEmpty()) {
            return tags;
        }
        for (String part : raw.split(",")) {
            String tag = part.trim();
            if (!tag.isEmpty()) {
                tags.add(tag);
            }
        }
        return tags;
    }

    private String limitLength(String raw, int max) {
        if (raw == null) {
            return null;
        }
        return raw.length() <= max ? raw : raw.substring(0, max);
    }

    private String displayName(User user) {
        if (user.getNickname() != null && !user.getNickname().trim().isEmpty()) {
            return user.getNickname();
        }
        return user.getAccount();
    }

    private String formatTime(LocalDateTime time) {
        return time == null ? null : TIME_FORMAT.format(time);
    }

    private String labelOf(int level) {
        if (level == MATCH_MUTUAL) {
            return LABEL_MUTUAL;
        }
        if (level == MATCH_ONE_WAY) {
            return LABEL_ONE_WAY;
        }
        return null;
    }

    private Integer requireUserId(HttpSession session) {
        Object userId = session == null ? null : session.getAttribute(SessionKeys.USER_ID);
        if (!(userId instanceof Integer)) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        return (Integer) userId;
    }

    private BusinessException param(String message) {
        return new BusinessException(ResultCode.PARAM_ERROR, message);
    }
}
