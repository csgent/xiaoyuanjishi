-- ============================================================
-- M11 看板预聚合：增量建表脚本（只新增 t_stat_daily，不改既有 16 张表的结构）
-- 目标库：campus_loop（MySQL 5.7.17）
-- 用法：mysql -uroot -p campus_loop < sql/upgrade_stat_daily.sql
-- 脚本可重复执行。
-- 注意：看板聚合已切换为 t_donation_audit 口径，存量库请先执行 upgrade_donation_audit.sql。
-- ============================================================

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS `t_stat_daily` (
  `stat_date` date NOT NULL COMMENT '统计日期（自然日）',
  `publish_count` int NOT NULL DEFAULT 0 COMMENT '发布量：当日新建物品数（t_item.created_at）',
  `deal_count` int NOT NULL DEFAULT 0 COMMENT '成交量：当日完成流转单数（order_status=3，finish_time）',
  `donation_count` int NOT NULL DEFAULT 0 COMMENT '捐赠量：当日审核通过数（t_donation_audit.audit_result=1，audit_time）',
  `breach_count` int NOT NULL DEFAULT 0 COMMENT '违约量：当日违约流转单数（order_status=5，finish_time）',
  `active_user_count` int NOT NULL DEFAULT 0 COMMENT '活跃用户数：当日有业务行为的去重用户数',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '首次聚合写入时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '最近一次聚合覆盖时间',
  PRIMARY KEY (`stat_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='看板日汇总表';

-- ------------------------------------------------------------
-- T-1 对账 SQL（验收用，把 '2026-12-18' 换成要核对的统计日）
-- 发布量：按 t_item.created_at 归属自然日；包含之后被下架/逻辑删除的物品，
--         与看板"当日发布"的历史口径保持一致（当日发生过即计入）。
-- 成交量/违约量：按 t_order.finish_time 归属自然日，分别取 order_status=3 / 5。
-- 捐赠量：按不可变审核事件表 t_donation_audit.audit_time 归属自然日，取 audit_result=1；
--         审核事件与捐赠状态变更在同一事务写入，不随 t_donation.updated_at 漂移。
-- 活跃用户数：下列 5 张明细表中，created_at 落在统计日内的用户去重数：
--         t_item.owner_id、t_order.initiator_id / receiver_id、
--         t_donation.donor_id、t_review.from_user_id、t_credit_log.user_id。
-- ------------------------------------------------------------
-- SELECT
--   (SELECT COUNT(*) FROM t_item WHERE created_at >= '2026-12-18 00:00:00' AND created_at < '2026-12-19 00:00:00') AS publish_count,
--   (SELECT COUNT(*) FROM t_order WHERE order_status = 3 AND finish_time >= '2026-12-18 00:00:00' AND finish_time < '2026-12-19 00:00:00') AS deal_count,
--   (SELECT COUNT(*) FROM t_donation_audit WHERE audit_result = 1 AND audit_time >= '2026-12-18 00:00:00' AND audit_time < '2026-12-19 00:00:00') AS donation_count,
--   (SELECT COUNT(*) FROM t_order WHERE order_status = 5 AND finish_time >= '2026-12-18 00:00:00' AND finish_time < '2026-12-19 00:00:00') AS breach_count;
