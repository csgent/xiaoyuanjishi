-- ============================================================
-- 可选演示数据：仅在本地演示/验收时手工加载，data.sql 不包含任何物品。
-- 前提：已执行 schema.sql + data.sql（存在 id=2/3/4 的演示用户与分类）。
-- 可重复执行：按标题判重，不会重复插入。
-- 用法：mysql --default-character-set=utf8mb4 campus_loop < sql/demo_seed.sql
-- ============================================================
SET NAMES utf8mb4;
USE `campus_loop`;

INSERT INTO `t_item` (`owner_id`, `title`, `category_id`, `condition_level`, `trade_mode`, `expect_item`, `price`, `campus`, `trade_place`, `description`, `status`, `view_count`, `is_deleted`, `created_at`, `updated_at`)
SELECT 2, '《高等数学》同济第七版 上下册', 13, '9', 'exchange', '考研英语真题或科学计算器', 0.00, '本部', '一食堂门口', '大一用过，少量铅笔批注，无缺页。希望换考研英语资料或科学计算器。', 1, 36, 0, NOW() - INTERVAL 12 DAY, NOW() - INTERVAL 12 DAY
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `t_item` WHERE `title` = '《高等数学》同济第七版 上下册');

INSERT INTO `t_item` (`owner_id`, `title`, `category_id`, `condition_level`, `trade_mode`, `expect_item`, `price`, `campus`, `trade_place`, `description`, `status`, `view_count`, `is_deleted`, `created_at`, `updated_at`)
SELECT 2, '罗技 M590 静音无线鼠标', 20, '8', 'consign', NULL, 69.00, '本部', '图书馆东门', '自用一年，双模连接正常，滚轮静音，附原装接收器。', 1, 58, 0, NOW() - INTERVAL 11 DAY, NOW() - INTERVAL 11 DAY
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `t_item` WHERE `title` = '罗技 M590 静音无线鼠标');

INSERT INTO `t_item` (`owner_id`, `title`, `category_id`, `condition_level`, `trade_mode`, `expect_item`, `price`, `campus`, `trade_place`, `description`, `status`, `view_count`, `is_deleted`, `created_at`, `updated_at`)
SELECT 3, '尤克里里 23 寸入门款', 37, '9', 'exchange', '宿舍台灯或收纳架', 0.00, '东校区', '学生活动中心', '社团招新用的入门琴，音准正常，送琴包和拨片。', 1, 22, 0, NOW() - INTERVAL 10 DAY, NOW() - INTERVAL 10 DAY
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `t_item` WHERE `title` = '尤克里里 23 寸入门款');

INSERT INTO `t_item` (`owner_id`, `title`, `category_id`, `condition_level`, `trade_mode`, `expect_item`, `price`, `campus`, `trade_place`, `description`, `status`, `view_count`, `is_deleted`, `created_at`, `updated_at`)
SELECT 4, '折叠露营椅（两把）', 31, '8', 'consign', NULL, 45.00, '南校区', '南门快递点', '露营活动后用不上了，两把一起出，承重 120kg。', 1, 15, 0, NOW() - INTERVAL 9 DAY, NOW() - INTERVAL 9 DAY
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `t_item` WHERE `title` = '折叠露营椅（两把）');

INSERT INTO `t_item` (`owner_id`, `title`, `category_id`, `condition_level`, `trade_mode`, `expect_item`, `price`, `campus`, `trade_place`, `description`, `status`, `view_count`, `is_deleted`, `created_at`, `updated_at`)
SELECT 2, '四六级真题全套（含听力）', 16, '8', 'exchange', '任意教材', 0.00, '本部', '二食堂门口', '真题册写过部分笔记，听力完整，换一本教材即可。', 1, 41, 0, NOW() - INTERVAL 8 DAY, NOW() - INTERVAL 8 DAY
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `t_item` WHERE `title` = '四六级真题全套（含听力）');

INSERT INTO `t_item` (`owner_id`, `title`, `category_id`, `condition_level`, `trade_mode`, `expect_item`, `price`, `campus`, `trade_place`, `description`, `status`, `view_count`, `is_deleted`, `created_at`, `updated_at`)
SELECT 4, '小米台灯 1S', 43, '9', 'consign', NULL, 59.00, '南校区', '宿舍楼下', '毕业清仓，调光正常，白色，无划痕。', 1, 33, 0, NOW() - INTERVAL 7 DAY, NOW() - INTERVAL 7 DAY
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `t_item` WHERE `title` = '小米台灯 1S');

INSERT INTO `t_item` (`owner_id`, `title`, `category_id`, `condition_level`, `trade_mode`, `expect_item`, `price`, `campus`, `trade_place`, `description`, `status`, `view_count`, `is_deleted`, `created_at`, `updated_at`)
SELECT 3, '羽毛球拍 双拍套装', 29, '8', 'exchange', '运动护具或瑜伽垫', 0.00, '东校区', '体育馆门口', '社团闲置，拍线完好，换瑜伽垫或护膝。', 1, 19, 0, NOW() - INTERVAL 6 DAY, NOW() - INTERVAL 6 DAY
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `t_item` WHERE `title` = '羽毛球拍 双拍套装');

INSERT INTO `t_item` (`owner_id`, `title`, `category_id`, `condition_level`, `trade_mode`, `expect_item`, `price`, `campus`, `trade_place`, `description`, `status`, `view_count`, `is_deleted`, `created_at`, `updated_at`)
SELECT 2, '吉他变调夹 + 备用弦', 37, '9', 'consign', NULL, 25.00, '本部', '图书馆东门', '换了大琴用不上，变调夹和两套备用弦一起出。', 1, 12, 0, NOW() - INTERVAL 5 DAY, NOW() - INTERVAL 5 DAY
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `t_item` WHERE `title` = '吉他变调夹 + 备用弦');

INSERT INTO `t_item` (`owner_id`, `title`, `category_id`, `condition_level`, `trade_mode`, `expect_item`, `price`, `campus`, `trade_place`, `description`, `status`, `view_count`, `is_deleted`, `created_at`, `updated_at`)
SELECT 4, '绿萝盆栽（带陶盆）', 58, '10', 'exchange', '多肉小盆栽', 0.00, '南校区', '宿舍楼下', '自己扦插养了半年，带白色陶盆，换一盆多肉。', 1, 27, 0, NOW() - INTERVAL 4 DAY, NOW() - INTERVAL 4 DAY
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `t_item` WHERE `title` = '绿萝盆栽（带陶盆）');

INSERT INTO `t_item` (`owner_id`, `title`, `category_id`, `condition_level`, `trade_mode`, `expect_item`, `price`, `campus`, `trade_place`, `description`, `status`, `view_count`, `is_deleted`, `created_at`, `updated_at`)
SELECT 3, '考研英语一 历年真题', 14, '9', 'exchange', '考研数学复习全书', 0.00, '东校区', '学生活动中心', '只做了阅读部分，留有空白，附答案解析册。', 1, 30, 0, NOW() - INTERVAL 3 DAY, NOW() - INTERVAL 3 DAY
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `t_item` WHERE `title` = '考研英语一 历年真题');

INSERT INTO `t_item` (`owner_id`, `title`, `category_id`, `condition_level`, `trade_mode`, `expect_item`, `price`, `campus`, `trade_place`, `description`, `status`, `view_count`, `is_deleted`, `created_at`, `updated_at`)
SELECT 2, '九成新 蓝牙音箱', 19, '9', 'consign', NULL, 88.00, '本部', '一食堂门口', '续航约 8 小时，音质好，送 Type-C 充电线。', 1, 47, 0, NOW() - INTERVAL 2 DAY, NOW() - INTERVAL 2 DAY
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `t_item` WHERE `title` = '九成新 蓝牙音箱');

INSERT INTO `t_item` (`owner_id`, `title`, `category_id`, `condition_level`, `trade_mode`, `expect_item`, `price`, `campus`, `trade_place`, `description`, `status`, `view_count`, `is_deleted`, `created_at`, `updated_at`)
SELECT 4, '宿舍收纳挂篮', 21, '9', 'consign', NULL, 12.50, '南校区', '南门快递店', '床头挂篮，免打孔，容量大，搬家出。', 1, 9, 0, NOW() - INTERVAL 1 DAY, NOW() - INTERVAL 1 DAY
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `t_item` WHERE `title` = '宿舍收纳挂篮');
