-- ============================================================
-- 校园闲置互助流转平台 数据库建表脚本
-- 目标库：campus_loop
-- 数据库版本：MySQL 5.7.17
-- 字符集：utf8mb4 / utf8mb4_general_ci
-- 说明：
--   1. 共 19 张表：手册要求的 15 张业务表 + t_appointment_slot（预约名额原子占位表）
--      + t_stat_daily（M11 看板日汇总表，每日 01:00 聚合 T-1，看板只读该表）
--      + t_donation_audit（M11 捐赠审核不可变时间事件表，看板捐赠量按本表统计）
--      + t_activity_join（活动报名记录表，(activity_id,user_id) 唯一）；
--      t_appointment_slot 用于 M05「同一时段同一地点上限 10 单」的并发控制，避免先查后插超发；
--   2. 全部使用 InnoDB，不建物理外键，关系由应用层维护；
--   3. 主键统一 int 自增，t_credit_log、t_oper_log 使用 bigint；
--   4. 金额字段统一为 10 位整数、2 位小数的 decimal；
--   5. 建表语句均带 IF NOT EXISTS，可重复执行。
--
-- 字段口径说明：
--   DDD 第五章（三）给出了 item / exchange_order / credit_log 的字段定义，
--   其余表按《Harness 开发提示词手册》的 15 表 t_ 口径落地；
--   为满足任务要求的查询索引，时间列统一命名为 created_at / updated_at。
-- ============================================================

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

CREATE DATABASE IF NOT EXISTS `campus_loop`
  DEFAULT CHARACTER SET utf8mb4
  COLLATE utf8mb4_general_ci;

USE `campus_loop`;

-- ------------------------------------------------------------
-- 1. 用户表
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `t_user` (
  `id` int NOT NULL AUTO_INCREMENT COMMENT '主键',
  `account` varchar(30) NOT NULL COMMENT '登录账号',
  `nickname` varchar(50) NOT NULL DEFAULT '' COMMENT '昵称',
  `password` varchar(100) NOT NULL COMMENT '密码摘要（SHA-256）',
  `real_name` varchar(50) DEFAULT NULL COMMENT '真实姓名/社团名称',
  `role` varchar(20) NOT NULL DEFAULT 'student' COMMENT '角色：admin/club/student',
  `student_no` varchar(20) DEFAULT NULL COMMENT '学号',
  `college` varchar(50) DEFAULT NULL COMMENT '学院',
  `campus` varchar(30) DEFAULT NULL COMMENT '所在校区',
  `phone` varchar(20) DEFAULT NULL COMMENT '联系电话',
  `avatar` varchar(255) DEFAULT NULL COMMENT '头像路径',
  `credit_score` int NOT NULL DEFAULT 100 COMMENT '诚信积分',
  `auth_status` tinyint NOT NULL DEFAULT 0 COMMENT '认证状态：0未认证 1已认证 2驳回',
  `club_id` int DEFAULT NULL COMMENT '所属社团用户id，社团账号指向自身',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '状态：1正常 0停用',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_account` (`account`),
  KEY `idx_role` (`role`),
  KEY `idx_club` (`club_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='用户表';

-- ------------------------------------------------------------
-- 2. 学生认证表
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `t_student_auth` (
  `id` int NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` int NOT NULL COMMENT '用户id',
  `student_no` varchar(20) NOT NULL COMMENT '学号',
  `real_name` varchar(50) DEFAULT NULL COMMENT '真实姓名',
  `college` varchar(50) DEFAULT NULL COMMENT '学院',
  `campus` varchar(30) DEFAULT NULL COMMENT '校区',
  `card_img` varchar(255) DEFAULT NULL COMMENT '学生证图片路径',
  `status` tinyint NOT NULL DEFAULT 0 COMMENT '审核状态：0待审核 1通过 2驳回',
  `audit_remark` varchar(255) DEFAULT NULL COMMENT '审核意见',
  `audit_time` datetime DEFAULT NULL COMMENT '审核时间',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '提交时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user` (`user_id`),
  KEY `idx_student_no` (`student_no`),
  KEY `idx_auth_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='学生认证表';

-- ------------------------------------------------------------
-- 3. 物品分类表
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `t_category` (
  `id` int NOT NULL AUTO_INCREMENT COMMENT '主键',
  `category_name` varchar(50) NOT NULL COMMENT '分类名称',
  `parent_id` int NOT NULL DEFAULT 0 COMMENT '上级分类id，一级分类为0',
  `sort_no` int NOT NULL DEFAULT 0 COMMENT '排序号',
  `is_show` tinyint NOT NULL DEFAULT 1 COMMENT '是否展示：1展示 0隐藏',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_parent_sort` (`parent_id`, `sort_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='物品分类表';

-- ------------------------------------------------------------
-- 4. 闲置物品表
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `t_item` (
  `id` int NOT NULL AUTO_INCREMENT COMMENT '主键',
  `owner_id` int NOT NULL COMMENT '发布人id',
  `title` varchar(100) NOT NULL COMMENT '物品标题',
  `category_id` int NOT NULL COMMENT '分类id',
  `condition_level` varchar(20) DEFAULT NULL COMMENT '成色',
  `trade_mode` varchar(20) NOT NULL DEFAULT 'exchange' COMMENT '流转方式：exchange/consign',
  `expect_item` varchar(100) DEFAULT NULL COMMENT '期望交换的物品',
  `price` decimal(10,2) NOT NULL DEFAULT 0.00 COMMENT '寄售价格',
  `campus` varchar(30) DEFAULT NULL COMMENT '所在校区',
  `trade_place` varchar(50) DEFAULT NULL COMMENT '建议面交地点',
  `description` varchar(1000) DEFAULT NULL COMMENT '物品描述',
  `cover_url` varchar(255) DEFAULT NULL COMMENT '封面图路径',
  `status` tinyint NOT NULL DEFAULT 0 COMMENT '状态：0待审核 1在售 2锁定 3下架 4删除',
  `view_count` int NOT NULL DEFAULT 0 COMMENT '浏览次数',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '是否删除：0正常 1已删除',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发布时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_status_category_created` (`status`, `category_id`, `created_at`),
  KEY `idx_status_deleted_created` (`status`, `is_deleted`, `created_at`, `id`),
  KEY `idx_status_deleted_price` (`status`, `is_deleted`, `price`),
  KEY `idx_owner_status` (`owner_id`, `status`),
  KEY `idx_campus_status` (`campus`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='闲置物品表';

-- ------------------------------------------------------------
-- 5. 物品图片表
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `t_item_image` (
  `id` int NOT NULL AUTO_INCREMENT COMMENT '主键',
  `item_id` int NOT NULL COMMENT '物品id',
  `img_url` varchar(255) NOT NULL COMMENT '图片路径',
  `sort_no` int NOT NULL DEFAULT 0 COMMENT '排序号，0为封面',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '上传时间',
  PRIMARY KEY (`id`),
  KEY `idx_item_sort` (`item_id`, `sort_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='物品图片表';

-- ------------------------------------------------------------
-- 6. 技能交换表
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `t_skill` (
  `id` int NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` int NOT NULL COMMENT '发布人id',
  `offer_tags` varchar(255) DEFAULT NULL COMMENT '我能提供的技能标签，逗号分隔',
  `need_tags` varchar(255) DEFAULT NULL COMMENT '我需要的技能标签，逗号分隔',
  `channels` varchar(100) DEFAULT NULL COMMENT '交换渠道，逗号分隔',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '状态：1有效 0已关闭',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发布时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_skill_user` (`user_id`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='技能交换表';

-- ------------------------------------------------------------
-- 7. 流转单表
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `t_order` (
  `id` int NOT NULL AUTO_INCREMENT COMMENT '主键',
  `order_no` varchar(32) NOT NULL COMMENT '流转单号',
  `mode` tinyint NOT NULL DEFAULT 0 COMMENT '流转方式：0交换 1寄售',
  `initiator_id` int NOT NULL COMMENT '发起方id',
  `receiver_id` int NOT NULL COMMENT '接收方id',
  `my_item_id` int DEFAULT NULL COMMENT '发起方换出物品id',
  `target_item_id` int DEFAULT NULL COMMENT '目标物品id',
  `order_status` tinyint NOT NULL DEFAULT 0 COMMENT '状态：0待确认 1已确认 2待面交 3完成 4取消 5违约',
  `end_reason` varchar(255) DEFAULT NULL COMMENT '取消或违约原因',
  `finish_time` datetime DEFAULT NULL COMMENT '完成时间',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order_no` (`order_no`),
  KEY `idx_initiator_status` (`initiator_id`, `order_status`),
  KEY `idx_receiver_status` (`receiver_id`, `order_status`),
  KEY `idx_order_created` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='流转单表';

-- ------------------------------------------------------------
-- 8. 面交预约表
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `t_appointment` (
  `id` int NOT NULL AUTO_INCREMENT COMMENT '主键',
  `order_id` int NOT NULL COMMENT '流转单id',
  `slot_start` datetime NOT NULL COMMENT '预约开始时间',
  `slot_end` datetime NOT NULL COMMENT '预约结束时间',
  `place` varchar(50) NOT NULL COMMENT '面交地点',
  `verify_code` varchar(64) NOT NULL COMMENT '核销码',
  `status` tinyint NOT NULL DEFAULT 0 COMMENT '状态：0待核销 1已核销 2已取消',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order_id` (`order_id`),
  UNIQUE KEY `uk_verify_code` (`verify_code`),
  KEY `idx_slot_place` (`slot_start`, `place`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='面交预约表';

-- ------------------------------------------------------------
-- 8.1 面交时段名额计数表
-- 以 (slot_start, place) 为主键做原子占位：UPDATE ... SET booked = booked + 1
-- WHERE booked < 10，0 行即表示该时段已满，避免并发预约超发。
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `t_appointment_slot` (
  `slot_start` datetime NOT NULL COMMENT '预约开始时间',
  `place` varchar(50) NOT NULL COMMENT '面交地点',
  `booked` int NOT NULL DEFAULT 0 COMMENT '已占用名额',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`slot_start`, `place`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='面交时段名额表';

-- ------------------------------------------------------------
-- 9. 履约评价表
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `t_review` (
  `id` int NOT NULL AUTO_INCREMENT COMMENT '主键',
  `order_id` int NOT NULL COMMENT '流转单id',
  `from_user_id` int NOT NULL COMMENT '评价人id',
  `to_user_id` int NOT NULL COMMENT '被评价人id',
  `score` tinyint NOT NULL DEFAULT 5 COMMENT '评分1-5',
  `content` varchar(500) DEFAULT NULL COMMENT '评价内容',
  `tags` varchar(255) DEFAULT NULL COMMENT '评价标签，逗号分隔',
  `is_anonymous` tinyint NOT NULL DEFAULT 0 COMMENT '是否匿名：0否 1是',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '评价时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order_from` (`order_id`, `from_user_id`),
  KEY `idx_review_to` (`to_user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='履约评价表';

-- ------------------------------------------------------------
-- 10. 捐赠记录表
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `t_donation` (
  `id` int NOT NULL AUTO_INCREMENT COMMENT '主键',
  `donor_id` int NOT NULL COMMENT '捐赠人id',
  `item_id` int NOT NULL COMMENT '捐赠物品id',
  `club_id` int NOT NULL COMMENT '接收社团用户id',
  `purpose` varchar(255) DEFAULT NULL COMMENT '捐赠用途',
  `status` tinyint NOT NULL DEFAULT 0 COMMENT '状态：0待审核 1通过 2驳回',
  `credential_no` varchar(32) DEFAULT NULL COMMENT '捐赠凭证编号',
  `reject_reason` varchar(255) DEFAULT NULL COMMENT '驳回原因',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '申请时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_credential_no` (`credential_no`),
  KEY `idx_donor_status` (`donor_id`, `status`),
  KEY `idx_club_status` (`club_id`, `status`),
  KEY `idx_donation_item` (`item_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='捐赠记录表';

-- ------------------------------------------------------------
-- 11. 诚信积分流水表
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `t_credit_log` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` int NOT NULL DEFAULT 0 COMMENT '用户id，0表示规则字典',
  `change_value` int NOT NULL COMMENT '变动值，正加负减',
  `after_value` int NOT NULL DEFAULT 0 COMMENT '变动后积分',
  `rule_code` varchar(30) DEFAULT NULL COMMENT '规则编码',
  `biz_no` varchar(64) DEFAULT NULL COMMENT '关联业务单号，规则字典固定为RULE_DICT',
  `remark` varchar(255) DEFAULT NULL COMMENT '变动说明',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发生时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_credit_biz` (`user_id`, `rule_code`, `biz_no`),
  KEY `idx_user_created` (`user_id`, `created_at`),
  KEY `idx_credit_biz_no` (`biz_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='诚信积分流水表';

-- ------------------------------------------------------------
-- 12. 站内消息表
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `t_message` (
  `id` int NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` int NOT NULL DEFAULT 0 COMMENT '接收人id，0表示消息模板',
  `template_code` varchar(30) DEFAULT NULL COMMENT '模板编码',
  `content` varchar(500) DEFAULT NULL COMMENT '消息正文',
  `biz_no` varchar(64) DEFAULT NULL COMMENT '关联业务单号，模板固定为TEMPLATE',
  `is_read` tinyint NOT NULL DEFAULT 0 COMMENT '是否已读：0未读 1已读',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '生成时间',
  PRIMARY KEY (`id`),
  KEY `idx_user_read` (`user_id`, `is_read`),
  KEY `idx_template_code` (`template_code`),
  UNIQUE KEY `uk_message_user_template_biz` (`user_id`, `template_code`, `biz_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='站内消息表';

-- ------------------------------------------------------------
-- 13. 举报表
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `t_report` (
  `id` int NOT NULL AUTO_INCREMENT COMMENT '主键',
  `reporter_id` int NOT NULL COMMENT '举报人id',
  `target_type` varchar(20) NOT NULL COMMENT '举报对象类型：item/user/order/activity',
  `target_id` int NOT NULL COMMENT '举报对象id',
  `reason` varchar(255) DEFAULT NULL COMMENT '举报原因',
  `status` tinyint NOT NULL DEFAULT 0 COMMENT '状态：0待处理 1已处置 2驳回',
  `handle_user` varchar(30) DEFAULT NULL COMMENT '处置人账号',
  `handle_remark` varchar(255) DEFAULT NULL COMMENT '处置意见',
  `handled_at` datetime DEFAULT NULL COMMENT '处置时间',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '举报时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_status_created` (`status`, `created_at`),
  KEY `idx_target` (`target_type`, `target_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='举报表';

-- ------------------------------------------------------------
-- 14. 校园活动表
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `t_activity` (
  `id` int NOT NULL AUTO_INCREMENT COMMENT '主键',
  `title` varchar(100) NOT NULL COMMENT '活动标题',
  `description` varchar(500) DEFAULT NULL COMMENT '活动说明',
  `club_id` int DEFAULT NULL COMMENT '主办社团用户id',
  `start_at` datetime NOT NULL COMMENT '开始时间',
  `end_at` datetime DEFAULT NULL COMMENT '结束时间',
  `place` varchar(100) DEFAULT NULL COMMENT '活动地点',
  `quota` int NOT NULL DEFAULT 0 COMMENT '名额，0表示不限',
  `joined` int NOT NULL DEFAULT 0 COMMENT '已报名人数',
  `status` tinyint NOT NULL DEFAULT 0 COMMENT '状态：0未开始 1进行中 2已结束 3已取消',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_activity_start` (`start_at`),
  KEY `idx_activity_club` (`club_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='校园活动表';

-- ------------------------------------------------------------
-- 15. 操作日志表
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `t_oper_log` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` int DEFAULT NULL COMMENT '操作人id',
  `user_name` varchar(30) DEFAULT NULL COMMENT '操作人账号',
  `role` varchar(20) DEFAULT NULL COMMENT '操作人角色',
  `oper_type` varchar(50) DEFAULT NULL COMMENT '操作类型',
  `oper_desc` varchar(255) DEFAULT NULL COMMENT '操作描述',
  `client_ip` varchar(50) DEFAULT NULL COMMENT '客户端ip',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
  PRIMARY KEY (`id`),
  KEY `idx_oper_user_created` (`user_id`, `created_at`),
  KEY `idx_oper_type_created` (`oper_type`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='操作日志表';

-- ------------------------------------------------------------
-- 16. 看板日汇总表（M11 新增）
-- 每日 01:00 由 AggregateJob 聚合 T-1 写入；以 stat_date 为主键覆盖写，
-- 重复执行不会追加行。看板接口只读本表，不实时聚合业务明细表。
-- ------------------------------------------------------------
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
-- 17. 捐赠审核事件表（M11 口径修复，新增表）
-- 每次审核在捐赠审核同一事务内写入；audit_time 为不可变审核时间，
-- 主键 donation_id 保证一笔申请只有一条审核事件。看板捐赠量按本表统计。
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `t_donation_audit` (
  `donation_id` int NOT NULL COMMENT '捐赠申请id（t_donation.id）',
  `audit_result` tinyint NOT NULL COMMENT '审核结果：1通过 2驳回',
  `audit_time` datetime NOT NULL COMMENT '审核生效时间（不可变）',
  PRIMARY KEY (`donation_id`),
  KEY `idx_audit_result_time` (`audit_result`, `audit_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='捐赠审核事件表';

-- ------------------------------------------------------------
-- 18. 活动报名记录表（活动 API-50 新增）
-- 同一活动同一用户仅一条记录，Redis 预占失败时由唯一键兜底拦截重复报名。
-- 不改 t_activity 既有字段；数据库名额扣减与报名写入必须同一事务。
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `t_activity_join` (
  `id` int NOT NULL AUTO_INCREMENT COMMENT '主键',
  `activity_id` int NOT NULL COMMENT '活动id（t_activity.id）',
  `user_id` int NOT NULL COMMENT '报名用户id（t_user.id）',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '报名时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_activity_user` (`activity_id`, `user_id`),
  KEY `idx_activity_join_user` (`user_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='活动报名记录表';

SET FOREIGN_KEY_CHECKS = 1;
