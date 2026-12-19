-- ============================================================
-- M11 看板捐赠量口径修复：新增 t_donation_audit 审核事件表并回填存量数据
-- 目标库：campus_loop（MySQL 5.7.17）
-- 用法：mysql -uroot -p campus_loop < sql/upgrade_donation_audit.sql
-- 说明：不改既有 16 张业务表字段；脚本可重复执行。
--       存量库先执行本脚本，再执行 sql/upgrade_stat_daily.sql 或部署新应用。
-- ============================================================

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS `t_donation_audit` (
  `donation_id` int NOT NULL COMMENT '捐赠申请id（t_donation.id）',
  `audit_result` tinyint NOT NULL COMMENT '审核结果：1通过 2驳回',
  `audit_time` datetime NOT NULL COMMENT '审核生效时间（不可变）',
  PRIMARY KEY (`donation_id`),
  KEY `idx_audit_result_time` (`audit_result`, `audit_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='捐赠审核事件表';

-- 存量回填：已审核申请（1 通过 / 2 驳回）各补一条审核事件。
-- 旧数据无独立审核时间，以 t_donation.updated_at 作为 audit_time；
-- 之后的新审核事件由 DonationServiceImpl 在审核同一事务写入，不再依赖 updated_at。
INSERT IGNORE INTO `t_donation_audit` (`donation_id`, `audit_result`, `audit_time`)
SELECT `id`, `status`, `updated_at`
  FROM `t_donation`
 WHERE `status` IN (1, 2);

-- ------------------------------------------------------------
-- 回填后校验（以下查询结果均应为 0）：
-- SELECT COUNT(*) FROM t_donation d
--   LEFT JOIN t_donation_audit a ON a.donation_id = d.id
--  WHERE d.status IN (1, 2) AND a.donation_id IS NULL;
-- SELECT COUNT(*) FROM t_donation_audit WHERE audit_result NOT IN (1, 2);
--
-- T-1 对账 SQL（把 '2026-12-18' 换成要核对的统计日）：
-- SELECT COUNT(*) AS donation_count FROM t_donation_audit
--  WHERE audit_result = 1
--    AND audit_time >= '2026-12-18 00:00:00' AND audit_time < '2026-12-19 00:00:00';
-- ------------------------------------------------------------
