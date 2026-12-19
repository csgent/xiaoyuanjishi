-- ============================================================
-- P0-4 通知与审计加固（存量库升级脚本，可重复执行）
-- 1) 清理历史重复消息，新增唯一键 (user_id, template_code, biz_no)
-- 2) 补充 REPORT_ACCEPTED / APPOINTMENT_REMINDER / CREDIT_CHANGED 模板
-- 新库直接执行 schema.sql + data.sql 即包含上述结构，无需再执行本脚本。
-- ============================================================

SET NAMES utf8mb4;
USE `campus_loop`;

-- 同一接收人 + 模板 + 业务单号只保留最早一条；模板区(user_id=0)不参与去重。
DELETE m1
FROM `t_message` m1
INNER JOIN `t_message` m2
  ON m1.`user_id` = m2.`user_id`
 AND m1.`template_code` = m2.`template_code`
 AND m1.`biz_no` = m2.`biz_no`
 AND m1.`id` > m2.`id`
WHERE m1.`user_id` <> 0;

-- 幂等加唯一键：已存在同名索引时执行空语句。
SET @uk_exists := (
    SELECT COUNT(*)
    FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 't_message'
      AND INDEX_NAME = 'uk_message_user_template_biz'
);
SET @ddl := IF(@uk_exists = 0,
    'ALTER TABLE `t_message` ADD UNIQUE KEY `uk_message_user_template_biz` (`user_id`, `template_code`, `biz_no`)',
    'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

INSERT INTO `t_message` (`user_id`, `template_code`, `content`, `biz_no`, `is_read`, `created_at`)
SELECT 0, 'REPORT_ACCEPTED',
       '举报（编号 {reportId}）处置结果：经核查成立，已对物品{target}采取下架措施。处置说明：{reason}。',
       'TEMPLATE', 0, '2024-01-01 00:00:00'
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM `t_message`
    WHERE `user_id` = 0 AND `biz_no` = 'TEMPLATE' AND `template_code` = 'REPORT_ACCEPTED'
);

INSERT INTO `t_message` (`user_id`, `template_code`, `content`, `biz_no`, `is_read`, `created_at`)
SELECT 0, 'APPOINTMENT_REMINDER',
       '温馨提醒：流转单 {orderNo} 的面交预约将于 {slotStart} 在 {place} 开始，请准时到场。',
       'TEMPLATE', 0, '2024-01-01 00:00:00'
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM `t_message`
    WHERE `user_id` = 0 AND `biz_no` = 'TEMPLATE' AND `template_code` = 'APPOINTMENT_REMINDER'
);

INSERT INTO `t_message` (`user_id`, `template_code`, `content`, `biz_no`, `is_read`, `created_at`)
SELECT 0, 'CREDIT_CHANGED',
       '您的诚信积分发生变动：{changeText}，当前积分 {afterScore}。业务单号：{bizNo}。',
       'TEMPLATE', 0, '2024-01-01 00:00:00'
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM `t_message`
    WHERE `user_id` = 0 AND `biz_no` = 'TEMPLATE' AND `template_code` = 'CREDIT_CHANGED'
);
