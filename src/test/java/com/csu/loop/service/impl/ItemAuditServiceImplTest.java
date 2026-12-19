package com.csu.loop.service.impl;

import static com.csu.loop.service.impl.AuditTestSupport.assertTransactional;
import static com.csu.loop.service.impl.AuditTestSupport.item;
import static com.csu.loop.service.impl.AuditTestSupport.report;
import static com.csu.loop.service.impl.AuditTestSupport.session;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.ResultCode;
import com.csu.loop.dto.ItemAuditRequest;
import com.csu.loop.dto.ItemBatchApproveRequest;
import com.csu.loop.dto.ItemRejectRequest;
import com.csu.loop.po.Item;
import com.csu.loop.po.Report;
import com.csu.loop.service.ItemService;
import com.csu.loop.service.impl.AuditTestSupport.Backend;
import com.csu.loop.service.impl.AuditTestSupport.CreditCall;
import com.csu.loop.service.impl.AuditTestSupport.NotificationCall;
import jakarta.servlet.http.HttpSession;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

public class ItemAuditServiceImplTest {

    private static ItemService service(Backend backend) {
        ItemService target = new ItemServiceImpl(
                backend.itemMapper(),
                null,
                null,
                backend.userMapper(),
                null,
                backend.reportMapper(),
                backend.operLogMapper(),
                null,
                backend.creditService(),
                backend.ruleEngine(),
                backend.notificationService());
        return AuditTestSupport.logged(ItemService.class, target, backend);
    }

    private static ItemRejectRequest rejectRequest(String reason, Integer targetStatus) {
        ItemRejectRequest request = new ItemRejectRequest();
        request.setReason(reason);
        request.setTargetStatus(targetStatus);
        return request;
    }

    private static ItemBatchApproveRequest batchRequest(Integer... itemIds) {
        ItemBatchApproveRequest request = new ItemBatchApproveRequest();
        request.setItemIds(Arrays.asList(itemIds));
        request.setReason(" 批量通过理由 ");
        return request;
    }

    @Test
    public void rejectLinksPendingReportsNotifiesPublisherAndDeductsOnlyOwner() {
        Backend backend = new Backend();
        Item item = item(601, 2, "违规物品", 0);
        Report first = report(71, 3, "item", 601, 0);
        Report second = report(72, 3, "item", 601, 0);
        backend.item(item).pending(first).pending(second);

        service(backend).reject(session(1), 601, rejectRequest(" 含禁售内容 ", null));

        assertEquals(Integer.valueOf(3), item.getStatus());
        for (Report handled : Arrays.asList(first, second)) {
            assertEquals(Integer.valueOf(1), handled.getStatus());
            assertEquals("admin", handled.getHandleUser());
            assertEquals("含禁售内容", handled.getHandleRemark());
            assertNotNull(handled.getHandledAt());
        }

        assertEquals(2, backend.credits.size());
        for (int i = 0; i < backend.credits.size(); i++) {
            CreditCall credit = backend.credits.get(i);
            assertEquals(Integer.valueOf(2), credit.userId);
            assertEquals(-15, credit.changeValue);
            assertEquals("REPORT_VALID", credit.ruleCode);
            assertEquals("REPORT_" + (i == 0 ? "71" : "72"), credit.bizNo);
            assertTrue(credit.remark.contains("含禁售内容"));
        }
        assertFalse("管理员自己不能产生信用分变动",
                backend.credits.stream().anyMatch(credit -> Integer.valueOf(1).equals(credit.userId)));

        assertEquals(3, backend.logs.size());
        assertEquals("REPORT_HANDLE", backend.logs.get(0).getOperType());
        assertEquals("REPORT_HANDLE", backend.logs.get(1).getOperType());
        assertEquals("ITEM_AUDIT", backend.logs.get(2).getOperType());
        for (int i = 0; i < backend.logs.size(); i++) {
            assertEquals("admin", backend.logs.get(i).getUserName());
            assertTrue(backend.logs.get(i).getOperDesc().contains("含禁售内容"));
        }
        assertTrue(backend.logs.get(0).getOperDesc().contains("举报#71"));
        assertTrue(backend.logs.get(1).getOperDesc().contains("举报#72"));
        assertTrue(backend.logs.get(2).getOperDesc().contains("关联举报#71,72"));

        assertEquals(1, backend.notifications.size());
        NotificationCall notification = backend.notifications.get(0);
        assertEquals(Integer.valueOf(2), notification.userId);
        assertEquals("AUDIT_RESULT", notification.templateCode);
        assertEquals("AUDIT_ITEM_601", notification.bizNo);
        assertEquals("物品《违规物品》", notification.variables.get("target"));
        assertEquals("不通过并已下架", notification.variables.get("result"));
        assertEquals("含禁售内容", notification.variables.get("remark"));

        assertEquals(
                Arrays.asList(
                        "item:601:0->3",
                        "report:71:0->1",
                        "credit:2:REPORT_VALID:REPORT_71:-15",
                        "log:REPORT_HANDLE",
                        "report:72:0->1",
                        "credit:2:REPORT_VALID:REPORT_72:-15",
                        "log:REPORT_HANDLE",
                        "log:ITEM_AUDIT",
                        "notify:2:AUDIT_RESULT:AUDIT_ITEM_601"),
                backend.events);
    }

    @Test
    public void rejectWithTargetStatusFourDeletesItemAndNotifiesPublisher() {
        Backend backend = new Backend();
        Item item = item(602, 2, "严重违规物品", 0);
        backend.item(item);

        service(backend).reject(session(1), 602, rejectRequest("含违法内容", 4));

        assertEquals(Integer.valueOf(4), item.getStatus());
        assertTrue(backend.credits.isEmpty());
        assertEquals(1, backend.logs.size());
        assertEquals("ITEM_AUDIT", backend.logs.get(0).getOperType());
        assertTrue(backend.logs.get(0).getOperDesc().contains("状态0→4，删除"));
        assertTrue(backend.logs.get(0).getOperDesc().contains("含违法内容"));
        assertFalse(backend.logs.get(0).getOperDesc().contains("关联举报#"));

        assertEquals(1, backend.notifications.size());
        NotificationCall notification = backend.notifications.get(0);
        assertEquals(Integer.valueOf(2), notification.userId);
        assertEquals("AUDIT_RESULT", notification.templateCode);
        assertEquals("AUDIT_ITEM_602", notification.bizNo);
        assertEquals("不通过并已删除", notification.variables.get("result"));
        assertEquals("含违法内容", notification.variables.get("remark"));

        assertEquals(
                Arrays.asList(
                        "item:602:0->4",
                        "log:ITEM_AUDIT",
                        "notify:2:AUDIT_RESULT:AUDIT_ITEM_602"),
                backend.events);
    }

    @Test
    public void rejectWithoutReasonReturns20001AndMakesNoMutation() {
        Backend backend = new Backend();
        Item item = item(603, 2, "待审物品", 0);
        Report report = report(73, 3, "item", 603, 0);
        backend.item(item).pending(report);

        try {
            service(backend).reject(session(1), 603, rejectRequest("   ", null));
            fail("空驳回理由应被拒绝");
        } catch (BusinessException e) {
            assertEquals(ResultCode.PARAM_ERROR.getCode(), e.getCode());
            assertEquals("驳回理由不能为空", e.getMessage());
        }

        assertTrue(backend.events.isEmpty());
        assertEquals(Integer.valueOf(0), item.getStatus());
        assertEquals(Integer.valueOf(0), report.getStatus());
        assertTrue(backend.credits.isEmpty());
        assertTrue(backend.logs.isEmpty());
        assertTrue(backend.notifications.isEmpty());
    }

    @Test
    public void auditRejectWithoutReasonReturns20001AndMakesNoMutation() {
        Backend backend = new Backend();
        Item item = item(604, 2, "待审物品", 0);
        Report report = report(74, 3, "item", 604, 0);
        backend.item(item).pending(report);
        ItemAuditRequest request = new ItemAuditRequest();
        request.setApproved(false);
        request.setReason("  ");

        try {
            service(backend).audit(session(1), 604, request);
            fail("审核驳回不填理由应被拒绝");
        } catch (BusinessException e) {
            assertEquals(ResultCode.PARAM_ERROR.getCode(), e.getCode());
            assertEquals("驳回理由不能为空", e.getMessage());
        }

        assertTrue(backend.events.isEmpty());
        assertEquals(Integer.valueOf(0), item.getStatus());
        assertEquals(Integer.valueOf(0), report.getStatus());
        assertTrue(backend.credits.isEmpty());
        assertTrue(backend.logs.isEmpty());
        assertTrue(backend.notifications.isEmpty());
    }

    @Test
    public void rejectRejectsTargetStatusOutsideThreeOrFour() {
        Backend backend = new Backend();
        Item item = item(605, 2, "待审物品", 0);
        backend.item(item);

        try {
            service(backend).reject(session(1), 605, rejectRequest("非法目标状态", 2));
            fail("驳回目标状态只能是 3 或 4");
        } catch (BusinessException e) {
            assertEquals(ResultCode.PARAM_ERROR.getCode(), e.getCode());
            assertEquals("驳回目标状态只能为3（下架）或4（删除）", e.getMessage());
        }

        assertTrue(backend.events.isEmpty());
        assertEquals(Integer.valueOf(0), item.getStatus());
        assertTrue(backend.credits.isEmpty());
        assertTrue(backend.logs.isEmpty());
        assertTrue(backend.notifications.isEmpty());
    }

    @Test
    public void auditApproveMovesPendingItemToOnSaleAndLeavesAdminCreditUntouched() {
        Backend backend = new Backend();
        Item item = item(606, 2, "合规物品", 0);
        backend.item(item);
        ItemAuditRequest request = new ItemAuditRequest();
        request.setApproved(true);

        service(backend).audit(session(1), 606, request);

        assertEquals(Integer.valueOf(1), item.getStatus());
        assertEquals(1, backend.logs.size());
        assertEquals("ITEM_AUDIT", backend.logs.get(0).getOperType());
        assertTrue(backend.logs.get(0).getOperDesc().contains("审核通过物品#606"));
        assertTrue(backend.logs.get(0).getOperDesc().contains("理由：审核通过"));
        assertTrue(backend.credits.isEmpty());
        assertTrue(backend.notifications.isEmpty());
        assertEquals(Arrays.asList("item:606:0->1", "log:ITEM_AUDIT"), backend.events);
    }

    @Test
    public void auditApproveOnStaleStatusReturns30002WithoutCreditOrLog() {
        Backend backend = new Backend();
        Item item = item(607, 2, "已下架物品", 3);
        backend.item(item);
        ItemAuditRequest request = new ItemAuditRequest();
        request.setApproved(true);

        try {
            service(backend).audit(session(1), 607, request);
            fail("已下架物品不能再次通过");
        } catch (BusinessException e) {
            assertEquals(ResultCode.ITEM_STATUS_INVALID.getCode(), e.getCode());
            assertEquals("物品不在待审核状态", e.getMessage());
        }

        assertEquals(Arrays.asList("item:607:0->1"), backend.events);
        assertEquals(Integer.valueOf(3), item.getStatus());
        assertTrue(backend.credits.isEmpty());
        assertTrue(backend.logs.isEmpty());
        assertTrue(backend.notifications.isEmpty());
    }

    @Test
    public void batchApproveStopsAtFirstStaleItemAndThrowsExactMessageWithoutLogs() {
        Backend backend = new Backend();
        backend.item(item(801, 2, "物品一", 0))
                .item(item(802, 2, "物品二", 0))
                .item(item(803, 2, "物品三", 3));

        try {
            service(backend).batchApprove(session(1), batchRequest(801, 802, 803));
            fail("批量中有状态已变化的物品应整体失败");
        } catch (BusinessException e) {
            assertEquals(ResultCode.ITEM_STATUS_INVALID.getCode(), e.getCode());
            assertEquals("部分物品状态已变化，请刷新", e.getMessage());
        }

        assertEquals(
                Arrays.asList("item:801:0->1", "item:802:0->1", "item:803:0->1"),
                backend.events);
        assertEquals(Integer.valueOf(3), backend.items.get(803).getStatus());
        assertTrue(backend.logs.isEmpty());
        assertTrue(backend.credits.isEmpty());
        assertTrue(backend.notifications.isEmpty());
    }

    @Test
    public void batchApproveUpdatesAllAndWritesReasonLogForEachItem() {
        Backend backend = new Backend();
        backend.item(item(811, 2, "物品一", 0))
                .item(item(812, 2, "物品二", 0))
                .item(item(813, 2, "物品三", 0));

        service(backend).batchApprove(session(1), batchRequest(811, 812, 813));

        assertEquals(Integer.valueOf(1), backend.items.get(811).getStatus());
        assertEquals(Integer.valueOf(1), backend.items.get(812).getStatus());
        assertEquals(Integer.valueOf(1), backend.items.get(813).getStatus());
        assertEquals(3, backend.logs.size());
        for (int i = 0; i < 3; i++) {
            assertEquals("ITEM_AUDIT", backend.logs.get(i).getOperType());
            assertEquals("admin", backend.logs.get(i).getUserName());
            assertTrue(backend.logs.get(i).getOperDesc().contains("批量审核通过物品#" + (811 + i)));
            assertTrue(backend.logs.get(i).getOperDesc().contains("理由：批量通过理由"));
        }
        assertTrue(backend.credits.isEmpty());
        assertTrue(backend.notifications.isEmpty());
        assertEquals(
                Arrays.asList(
                        "item:811:0->1",
                        "item:812:0->1",
                        "item:813:0->1",
                        "log:ITEM_AUDIT",
                        "log:ITEM_AUDIT",
                        "log:ITEM_AUDIT"),
                backend.events);
    }

    @Test
    public void batchApproveRejectsEmptyAndOversizedItemListBeforeAnyUpdate() {
        Backend backend = new Backend();
        backend.item(item(821, 2, "物品", 0));
        ItemBatchApproveRequest empty = new ItemBatchApproveRequest();
        empty.setItemIds(Collections.emptyList());
        try {
            service(backend).batchApprove(session(1), empty);
            fail("空物品编号列表应被拒绝");
        } catch (BusinessException e) {
            assertEquals(ResultCode.PARAM_ERROR.getCode(), e.getCode());
            assertEquals("物品编号不能为空", e.getMessage());
        }

        ItemBatchApproveRequest tooMany = new ItemBatchApproveRequest();
        tooMany.setItemIds(Collections.nCopies(101, 821));
        try {
            service(backend).batchApprove(session(1), tooMany);
            fail("一次超过 100 条应被拒绝");
        } catch (BusinessException e) {
            assertEquals(ResultCode.PARAM_ERROR.getCode(), e.getCode());
            assertEquals("单次批量最多审核100条", e.getMessage());
        }

        assertTrue(backend.events.isEmpty());
        assertEquals(Integer.valueOf(0), backend.items.get(821).getStatus());
        assertTrue(backend.logs.isEmpty());
    }

    @Test
    public void batchApproveRejectsNullItemIdBeforeUpdatingIt() {
        Backend backend = new Backend();
        backend.item(item(831, 2, "物品", 0));
        ItemBatchApproveRequest request = new ItemBatchApproveRequest();
        request.setItemIds(Arrays.asList(831, null));

        try {
            service(backend).batchApprove(session(1), request);
            fail("空物品编号应被拒绝");
        } catch (BusinessException e) {
            assertEquals(ResultCode.PARAM_ERROR.getCode(), e.getCode());
            assertEquals("物品编号不能为空", e.getMessage());
        }

        assertEquals(Arrays.asList("item:831:0->1"), backend.events);
        assertTrue(backend.logs.isEmpty());
    }

    @Test
    public void mutatingAuditMethodsAreTransactionalWithRollbackForException() throws Exception {
        assertTransactional(
                ItemServiceImpl.class,
                "audit",
                HttpSession.class,
                Integer.class,
                ItemAuditRequest.class);
        assertTransactional(
                ItemServiceImpl.class,
                "reject",
                HttpSession.class,
                Integer.class,
                ItemRejectRequest.class);
        assertTransactional(
                ItemServiceImpl.class,
                "batchApprove",
                HttpSession.class,
                ItemBatchApproveRequest.class);
    }
}
