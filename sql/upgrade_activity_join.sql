-- ============================================================
-- 活动报名（API-50）：新增 t_activity_join 表
-- 目标库：campus_loop（MySQL 5.7.17）
-- 用法：mysql -uroot -p campus_loop < sql/upgrade_activity_join.sql
-- 说明：只新增表，不修改 t_activity 等既有表字段；脚本可重复执行。
--       Redis 名额键需在活动结束前开启应用，由 ActivityQuotaCleanupJob 清理；
--       手动清理示例：DEL loop:activity:quota:{活动id}（不得改为其它键名）。
-- ============================================================

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS `t_activity_join` (
  `id` int NOT NULL AUTO_INCREMENT COMMENT '主键',
  `activity_id` int NOT NULL COMMENT '活动id（t_activity.id）',
  `user_id` int NOT NULL COMMENT '报名用户id（t_user.id）',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '报名时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_activity_user` (`activity_id`, `user_id`),
  KEY `idx_activity_join_user` (`user_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='活动报名记录表';

-- 回滚（仅在尚未产生业务数据时手动执行）：
-- DROP TABLE IF EXISTS `t_activity_join`;
