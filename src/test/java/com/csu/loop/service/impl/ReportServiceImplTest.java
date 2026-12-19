package com.csu.loop.service.impl;

import static com.csu.loop.service.impl.AuditTestSupport.assertTransactional;
import static com.csu.loop.service.impl.AuditTestSupport.item;
import static com.csu.loop.service.impl.AuditTestSupport.report;
import static com.csu.loop.service.impl.AuditTestSupport.session;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.ResultCode;
import com.csu.loop.dto.ReportHandleRequest;
import com.csu.loop.po.Item;
import com.csu.loop.po.Report;
import com.csu.loop.service.ReportService;
import com.csu.loop.service.impl.AuditTestSupport.Backend;
import com.csu.loop.service.impl.AuditTestSupport.CreditCall;
import com.csu.loop.service.impl.AuditTestSupport.NotificationCall;
import jakarta.servlet.http.HttpSession;
import java.util.Arrays;
import org.junit.Test;

public class ReportServiceImplTest {

    private static ReportService service(Backend backend) {
        ReportService target = new ReportServiceImpl(
                backend.userMapper(),
                backend.reportMapper(),
                backend.itemMapper(),
                backend.creditService(),
                backend.ruleEngine(),
                backend.operLogMapper(),
                backend.notificationService());
        return AuditTestSupport.logged(ReportService.class, target, backend);
    }

    private static ReportHandleRequest request(Boolean accepted, String reason) {
        ReportHandleRequest request = new ReportHandleRequest();
        request.setAccepted(accepted);
        request.setReason(reason);
        return request;
    }

    @Test
    public void establishedReportMarksReportDeductsOwnerOffShelvesItemAndWritesBothLogs() {
        Backend backend = new Backend();
        Report report = report(41, 3, "item", 501, 0);
        Item item = item(501, 2, "违规物品", 1);
        backend.report(report).item(item);
        ReportService service = service(backend);

        service.handle(session(1), 41, request(true, " 经核实为禁售物品 "));

        assertEquals(Integer.valueOf(1), report.getStatus());
        assertEquals("admin", report.getHandleUser());
        assertEquals("经核实为禁售物品", report.getHandleRemark());
        assertNotNull(report.getHandledAt());

        assertEquals(Integer.valueOf(3), item.getStatus());

        assertEquals(1, backend.credits.size());
        CreditCall credit = backend.credits.get(0);
        assertEquals(Integer.valueOf(2), credit.userId);
        assertEquals(-15, credit.changeValue);
        assertEquals("REPORT_VALID", credit.ruleCode);
        assertEquals("REPORT_41", credit.bizNo);
        assertTrue(credit.remark.contains("经核实为禁售物品"));

        assertEquals(2, backend.logs.size());
        assertEquals("REPORT_HANDLE", backend.logs.get(0).getOperType());
        assertEquals("ITEM_OFF_SHELF", backend.logs.get(1).getOperType());
        assertEquals("admin", backend.logs.get(0).getUserName());
        assertEquals("admin", backend.logs.get(1).getUserName());
        assertEquals(Integer.valueOf(1), backend.logs.get(0).getUserId());
        assertEquals(Integer.valueOf(1), backend.logs.get(1).getUserId());
        assertTrue(backend.logs.get(0).getOperDesc().contains("经核实为禁售物品"));
        assertTrue(backend.logs.get(1).getOperDesc().contains("经核实为禁售物品"));
        assertTrue(backend.logs.get(0).getOperDesc().contains("举报#41"));
        assertTrue(backend.logs.get(1).getOperDesc().contains("物品#501"));

        assertEquals(2, backend.notifications.size());
        NotificationCall reporterNote = backend.notifications.get(0);
        assertEquals(Integer.valueOf(3), reporterNote.userId);
        assertEquals("REPORT_ACCEPTED", reporterNote.templateCode);
        assertEquals("REPORT_41", reporterNote.bizNo);
        assertEquals("41", reporterNote.variables.get("reportId"));
        assertEquals("「违规物品」", reporterNote.variables.get("target"));
        assertEquals("经核实为禁售物品", reporterNote.variables.get("reason"));
        NotificationCall ownerNote = backend.notifications.get(1);
        assertEquals(Integer.valueOf(2), ownerNote.userId);
        assertEquals("REPORT_ACCEPTED", ownerNote.templateCode);
        assertEquals("REPORT_41", ownerNote.bizNo);
        assertEquals(
                Arrays.asList(
                        "report:41:0->1",
                        "credit:2:REPORT_VALID:REPORT_41:-15",
                        "item:501:1->3",
                        "log:REPORT_HANDLE",
                        "log:ITEM_OFF_SHELF",
                        "notify:3:REPORT_ACCEPTED:REPORT_41",
                        "notify:2:REPORT_ACCEPTED:REPORT_41"),
                backend.events);
    }

    @Test
    public void dismissedReportClosesAndNotifiesReporterWithoutCreditOrItemChange() {
        Backend backend = new Backend();
        Report report = report(42, 3, "review", 900, 0);
        backend.report(report);
        ReportService service = service(backend);

        service.handle(session(1), 42, request(false, " 证据不足 "));

        assertEquals(Integer.valueOf(2), report.getStatus());
        assertEquals("admin", report.getHandleUser());
        assertEquals("证据不足", report.getHandleRemark());
        assertNotNull(report.getHandledAt());
        assertTrue(backend.credits.isEmpty());
        assertTrue(backend.items.isEmpty());
        assertEquals(1, backend.logs.size());
        assertEquals("REPORT_HANDLE", backend.logs.get(0).getOperType());
        assertEquals("admin", backend.logs.get(0).getUserName());
        assertTrue(backend.logs.get(0).getOperDesc().contains("review#900"));
        assertTrue(backend.logs.get(0).getOperDesc().contains("证据不足"));

        assertEquals(1, backend.notifications.size());
        NotificationCall notification = backend.notifications.get(0);
        assertEquals(Integer.valueOf(3), notification.userId);
        assertEquals("REPORT_RESULT", notification.templateCode);
        assertEquals("REPORT_42", notification.bizNo);
        assertEquals("42", notification.variables.get("reportId"));
        assertEquals("证据不足", notification.variables.get("reason"));

        assertEquals(
                Arrays.asList(
                        "report:42:0->2",
                        "log:REPORT_HANDLE",
                        "notify:3:REPORT_RESULT:REPORT_42"),
                backend.events);
    }

    @Test
    public void blankReasonIsRejectedBeforeAnyReadOrMutation() {
        Backend backend = new Backend();
        Report report = report(43, 3, "item", 503, 0);
        Item item = item(503, 2, "物品", 1);
        backend.report(report).item(item);

        try {
            service(backend).handle(session(1), 43, request(true, "   "));
            fail("空白处置理由应被拒绝");
        } catch (BusinessException e) {
            assertEquals(ResultCode.PARAM_ERROR.getCode(), e.getCode());
            assertEquals("处置理由不能为空", e.getMessage());
        }

        assertTrue(backend.events.isEmpty());
        assertEquals(Integer.valueOf(0), report.getStatus());
        assertEquals(Integer.valueOf(1), item.getStatus());
        assertTrue(backend.credits.isEmpty());
        assertTrue(backend.logs.isEmpty());
        assertTrue(backend.notifications.isEmpty());
    }

    @Test
    public void missingConclusionIsRejectedWith20001() {
        Backend backend = new Backend();
        Report report = report(44, 3, "item", 504, 0);
        backend.report(report);

        try {
            service(backend).handle(session(1), 44, request(null, "说明"));
            fail("缺少处置结论应被拒绝");
        } catch (BusinessException e) {
            assertEquals(ResultCode.PARAM_ERROR.getCode(), e.getCode());
            assertEquals("处置结论不能为空", e.getMessage());
        }

        assertTrue(backend.events.isEmpty());
        assertEquals(Integer.valueOf(0), report.getStatus());
    }

    @Test
    public void alreadyHandledReportIsRejectedWithoutDeductionOrOffShelf() {
        Backend backend = new Backend();
        Report report = report(45, 3, "item", 505, 1);
        Item item = item(505, 2, "物品", 1);
        backend.report(report).item(item);

        try {
            service(backend).handle(session(1), 45, request(true, "再次处置"));
            fail("已处置的举报应被拒绝");
        } catch (BusinessException e) {
            assertEquals(ResultCode.REPORT_STATUS_INVALID.getCode(), e.getCode());
            assertEquals("举报已处置，请勿重复操作", e.getMessage());
        }

        assertTrue(backend.events.isEmpty());
        assertEquals(Integer.valueOf(1), report.getStatus());
        assertEquals(Integer.valueOf(1), item.getStatus());
        assertTrue(backend.credits.isEmpty());
        assertTrue(backend.logs.isEmpty());
        assertTrue(backend.notifications.isEmpty());
    }

    @Test
    public void losingRaceOnReportUpdateDoesNotDeductOrOffShelf() {
        Backend backend = new Backend();
        Report report = report(46, 3, "item", 506, 0);
        Item item = item(506, 2, "物品", 1);
        backend.report(report).item(item);
        backend.forcedMarkHandledResult = 0;

        try {
            service(backend).handle(session(1), 46, request(true, "核实成立"));
            fail("条件更新未命中的举报应被拒绝");
        } catch (BusinessException e) {
            assertEquals(ResultCode.REPORT_STATUS_INVALID.getCode(), e.getCode());
            assertEquals("举报已处置，请勿重复操作", e.getMessage());
        }

        assertEquals(Arrays.asList("report:46:0->1"), backend.events);
        assertEquals(Integer.valueOf(0), report.getStatus());
        assertEquals(Integer.valueOf(1), item.getStatus());
        assertTrue(backend.credits.isEmpty());
        assertTrue(backend.logs.isEmpty());
        assertTrue(backend.notifications.isEmpty());
    }

    @Test
    public void alreadyOffShelfItemStillDeductsAndLogsWithoutSecondStatusUpdate() {
        Backend backend = new Backend();
        Report report = report(47, 3, "item", 507, 0);
        Item item = item(507, 2, "已下架物品", 3);
        backend.report(report).item(item);

        service(backend).handle(session(1), 47, request(true, "复核成立"));

        assertEquals(Integer.valueOf(1), report.getStatus());
        assertEquals(Integer.valueOf(3), item.getStatus());
        assertEquals(1, backend.credits.size());
        assertEquals(Integer.valueOf(2), backend.credits.get(0).userId);
        assertEquals("REPORT_47", backend.credits.get(0).bizNo);
        assertEquals(2, backend.logs.size());
        assertEquals("REPORT_HANDLE", backend.logs.get(0).getOperType());
        assertEquals("ITEM_OFF_SHELF", backend.logs.get(1).getOperType());
        assertTrue(backend.logs.get(1).getOperDesc().contains("当前状态3"));
        assertEquals(2, backend.notifications.size());
        assertEquals("REPORT_ACCEPTED", backend.notifications.get(0).templateCode);
        assertEquals("REPORT_ACCEPTED", backend.notifications.get(1).templateCode);
        assertEquals(
                Arrays.asList(
                        "report:47:0->1",
                        "credit:2:REPORT_VALID:REPORT_47:-15",
                        "log:REPORT_HANDLE",
                        "log:ITEM_OFF_SHELF",
                        "notify:3:REPORT_ACCEPTED:REPORT_47",
                        "notify:2:REPORT_ACCEPTED:REPORT_47"),
                backend.events);
    }

    @Test
    public void missingReportReturns90001() {
        Backend backend = new Backend();
        try {
            service(backend).handle(session(1), 999, request(true, "说明"));
            fail("不存在的举报应返回 90001");
        } catch (BusinessException e) {
            assertEquals(ResultCode.REPORT_NOT_FOUND.getCode(), e.getCode());
        }
        assertTrue(backend.events.isEmpty());
        assertTrue(backend.notifications.isEmpty());
    }

    @Test
    public void handleIsTransactionalWithRollbackForException() throws Exception {
        assertTransactional(
                ReportServiceImpl.class,
                "handle",
                HttpSession.class,
                Integer.class,
                ReportHandleRequest.class);
    }

    @Test
    public void acceptedReportForNonItemTargetIsRejectedWithoutMutation() {
        Backend backend = new Backend();
        Report report = report(48, 3, "review", 900, 0);
        backend.report(report);

        try {
            service(backend).handle(session(1), 48, request(true, "成立"));
            fail("举报成立仅支持物品目标");
        } catch (BusinessException e) {
            assertEquals(ResultCode.PARAM_ERROR.getCode(), e.getCode());
        }

        assertTrue(backend.events.isEmpty());
        assertEquals(Integer.valueOf(0), report.getStatus());
        assertNull(backend.items.get(report.getTargetId()));
    }
}
