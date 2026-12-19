package com.csu.loop.service.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.fail;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.DonationStatus;
import com.csu.loop.common.ResultCode;
import com.csu.loop.common.Role;
import com.csu.loop.common.SessionKeys;
import com.csu.loop.common.util.CredentialNoGenerator;
import com.csu.loop.dto.DonationReviewRequest;
import com.csu.loop.mapper.DonationAuditMapper;
import com.csu.loop.mapper.DonationMapper;
import com.csu.loop.mapper.ItemMapper;
import com.csu.loop.mapper.UserMapper;
import com.csu.loop.po.Donation;
import com.csu.loop.po.DonationAudit;
import com.csu.loop.po.User;
import com.csu.loop.service.NotificationService;
import jakarta.servlet.http.HttpSession;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

/**
 * 捐赠审核事件：只有捐赠状态条件更新成功后才写入不可变审核事件，
 * 且事件写入必须在物品解锁与通知之前完成。
 */
public class DonationServiceImplTest {

    @Test
    public void approveInsertsAuditEventBeforeItemUpdate() {
        Donation donation = pendingDonation(101);
        List<String> events = new ArrayList<>();
        List<DonationAudit> audits = new ArrayList<>();
        DonationServiceImpl service = newService(donation, events, audit -> {
            events.add("audit");
            audits.add(audit);
            return 1;
        }, true);

        DonationReviewRequest request = new DonationReviewRequest();
        request.setApproved(true);
        request.setPurpose("公益");

        service.review(session(200), 101, request);

        assertEquals(Integer.valueOf(DonationStatus.APPROVED), donation.getStatus());
        assertEquals(1, audits.size());
        assertEquals(Integer.valueOf(101), audits.get(0).getDonationId());
        assertEquals(Integer.valueOf(DonationStatus.APPROVED), audits.get(0).getAuditResult());
        assertEquals(Arrays.asList("donation-update", "audit", "item-update", "notify"), events);
    }

    @Test
    public void rejectInsertsAuditEventBeforeItemUpdate() {
        Donation donation = pendingDonation(102);
        List<String> events = new ArrayList<>();
        List<DonationAudit> audits = new ArrayList<>();
        DonationServiceImpl service = newService(donation, events, audit -> {
            events.add("audit");
            audits.add(audit);
            return 1;
        }, true);

        DonationReviewRequest request = new DonationReviewRequest();
        request.setApproved(false);
        request.setRejectReason("不符合接收条件");

        service.review(session(200), 102, request);

        assertEquals(Integer.valueOf(DonationStatus.REJECTED), donation.getStatus());
        assertEquals(1, audits.size());
        assertEquals(Integer.valueOf(102), audits.get(0).getDonationId());
        assertEquals(Integer.valueOf(DonationStatus.REJECTED), audits.get(0).getAuditResult());
        assertEquals(Arrays.asList("donation-update", "audit", "item-update", "notify"), events);
    }

    @Test
    public void repeatedReviewDoesNotInsertAnotherAudit() {
        Donation donation = pendingDonation(103);
        List<String> events = new ArrayList<>();
        List<DonationAudit> audits = new ArrayList<>();
        DonationServiceImpl service = newService(donation, events, audit -> {
            events.add("audit");
            audits.add(audit);
            return 1;
        }, true);
        DonationReviewRequest request = new DonationReviewRequest();
        request.setApproved(true);

        service.review(session(200), 103, request);
        try {
            service.review(session(200), 103, request);
            fail("repeated review must be rejected");
        } catch (BusinessException expected) {
            assertEquals(ResultCode.ORDER_STATUS_INVALID.getCode(), expected.getCode());
        }

        assertEquals(1, audits.size());
        assertEquals(Arrays.asList("donation-update", "audit", "item-update", "notify"), events);
    }

    @Test
    public void losingRaceReviewDoesNotInsertAudit() {
        Donation donation = pendingDonation(104);
        List<String> events = new ArrayList<>();
        List<DonationAudit> audits = new ArrayList<>();
        DonationServiceImpl service = newService(donation, events, audit -> {
            events.add("audit");
            audits.add(audit);
            return 1;
        }, false);
        DonationReviewRequest request = new DonationReviewRequest();
        request.setApproved(true);

        try {
            service.review(session(200), 104, request);
            fail("conditional update returning 0 must fail the review");
        } catch (BusinessException expected) {
            assertEquals(ResultCode.ORDER_STATUS_INVALID.getCode(), expected.getCode());
        }

        assertEquals(Integer.valueOf(DonationStatus.PENDING), donation.getStatus());
        assertEquals(0, audits.size());
        assertFalse(events.contains("item-update"));
        assertFalse(events.contains("notify"));
    }

    @Test
    public void auditInsertFailureAbortsReviewBeforeItemUpdateAndNotification() {
        Donation donation = pendingDonation(105);
        List<String> events = new ArrayList<>();
        DonationServiceImpl service = newService(donation, events, audit -> {
            events.add("audit");
            throw new IllegalStateException("audit insert failed");
        }, true);
        DonationReviewRequest request = new DonationReviewRequest();
        request.setApproved(true);

        try {
            service.review(session(200), 105, request);
            fail("audit insert failure must abort the review");
        } catch (IllegalStateException expected) {
            assertEquals("audit insert failed", expected.getMessage());
        }

        assertEquals(Arrays.asList("donation-update", "audit"), events);
        assertFalse(events.contains("item-update"));
        assertFalse(events.contains("notify"));
    }

    private static Donation pendingDonation(int id) {
        Donation donation = new Donation();
        donation.setId(id);
        donation.setDonorId(10);
        donation.setItemId(20);
        donation.setClubId(200);
        donation.setStatus(DonationStatus.PENDING);
        return donation;
    }

    private static DonationServiceImpl newService(Donation donation, List<String> events,
                                                  DonationAuditMapper auditMapper, boolean updateSucceeds) {
        DonationMapper donationMapper = (DonationMapper) Proxy.newProxyInstance(
                DonationMapper.class.getClassLoader(),
                new Class<?>[]{DonationMapper.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if ("selectById".equals(name)) {
                        return donation;
                    }
                    if ("approve".equals(name)) {
                        events.add("donation-update");
                        if (!updateSucceeds || donation.getStatus() != DonationStatus.PENDING) {
                            return 0;
                        }
                        donation.setStatus(DonationStatus.APPROVED);
                        donation.setPurpose((String) args[1]);
                        donation.setCredentialNo((String) args[2]);
                        return 1;
                    }
                    if ("reject".equals(name)) {
                        events.add("donation-update");
                        if (!updateSucceeds || donation.getStatus() != DonationStatus.PENDING) {
                            return 0;
                        }
                        donation.setStatus(DonationStatus.REJECTED);
                        donation.setRejectReason((String) args[1]);
                        return 1;
                    }
                    if ("selectLatestCredentialNo".equals(name)) {
                        return null;
                    }
                    return null;
                });
        ItemMapper itemMapper = (ItemMapper) Proxy.newProxyInstance(
                ItemMapper.class.getClassLoader(),
                new Class<?>[]{ItemMapper.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if ("selectByIds".equals(name)) {
                        return Collections.emptyList();
                    }
                    if ("updateStatus".equals(name)) {
                        events.add("item-update");
                        return 1;
                    }
                    return null;
                });
        User club = new User();
        club.setId(200);
        club.setRole(Role.CLUB);
        club.setStatus(1);
        UserMapper userMapper = (UserMapper) Proxy.newProxyInstance(
                UserMapper.class.getClassLoader(),
                new Class<?>[]{UserMapper.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if ("selectById".equals(name)) {
                        return club;
                    }
                    if ("selectByIds".equals(name)) {
                        return Collections.emptyList();
                    }
                    return null;
                });
        NotificationService notificationService = (userId, templateCode, bizNo, variables) ->
                events.add("notify");
        return new DonationServiceImpl(donationMapper, auditMapper, itemMapper, userMapper,
                notificationService, null, new CredentialNoGenerator(donationMapper));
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
}
