-- ============================================================
-- API-42 / API-43 上线增量脚本（存量库可重复执行）
-- 说明：仅补充举报处置结果通知模板，不改表结构；
--       新库直接执行 data.sql 即包含 REPORT_RESULT 模板，无需再执行本脚本。
-- ============================================================

SET NAMES utf8mb4;
USE `campus_loop`;

INSERT INTO `t_message` (`user_id`, `template_code`, `content`, `biz_no`, `is_read`, `created_at`)
SELECT 0,
       'REPORT_RESULT',
       '您提交的举报（编号 {reportId}）经核查不成立，已关闭。处置说明：{reason}。',
       'TEMPLATE',
       0,
       '2024-01-01 00:00:00'
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1
    FROM `t_message`
    WHERE `user_id` = 0
      AND `biz_no` = 'TEMPLATE'
      AND `template_code` = 'REPORT_RESULT'
);
