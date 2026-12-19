-- 仅用于本地开发/性能验收：向 campus_loop.t_item 追加 10 万条可识别的性能样本。
-- 不删除、不修改既有数据；重复执行会继续追加。请先备份数据库并确认在开发环境执行。
-- 用法：mysql --default-character-set=utf8mb4 campus_loop < scripts/seed-perf-100k.sql
SET NAMES utf8mb4;

INSERT INTO t_item (
    owner_id, title, category_id, condition_level, trade_mode, expect_item,
    price, campus, trade_place, description, cover_url, status, view_count,
    is_deleted, created_at, updated_at
)
SELECT
    1 + MOD(n, 4) AS owner_id,
    CASE MOD(n, 10)
        WHEN 0 THEN CONCAT('高等数学教材 性能样本 ', LPAD(n, 6, '0'))
        WHEN 1 THEN CONCAT('四六级考试资料 性能样本 ', LPAD(n, 6, '0'))
        ELSE CONCAT('校园闲置物品 性能样本 ', LPAD(n, 6, '0'))
    END AS title,
    1 + MOD(n, 60) AS category_id,
    CAST(1 + MOD(n, 10) AS CHAR) AS condition_level,
    CASE WHEN MOD(n, 4) = 0 THEN 'exchange' ELSE 'consign' END AS trade_mode,
    CASE WHEN MOD(n, 4) = 0 THEN '任意等价闲置' ELSE NULL END AS expect_item,
    CASE WHEN MOD(n, 4) = 0 THEN CAST(0.00 AS DECIMAL(10,2))
         ELSE CAST(ROUND(10 + MOD(n, 99900) / 100, 2) AS DECIMAL(10,2)) END AS price,
    CASE MOD(n, 4)
        WHEN 0 THEN '本部'
        WHEN 1 THEN '东校区'
        WHEN 2 THEN '南校区'
        ELSE '铁道校区'
    END AS campus,
    CONCAT('性能验收交易点 ', 1 + MOD(n, 20)) AS trade_place,
    CASE MOD(n, 7)
        WHEN 0 THEN CONCAT('功能正常的计算器，编号', n, '，支持验货')
        WHEN 1 THEN CONCAT('考研复习资料，编号', n, '，有笔记')
        ELSE CONCAT('性能测试描述，编号', n, '，成色良好')
    END AS description,
    NULL AS cover_url,
    CASE WHEN MOD(n, 20) < 16 THEN 1 WHEN MOD(n, 20) < 19 THEN 3 ELSE 0 END AS status,
    MOD(n, 500) AS view_count,
    0 AS is_deleted,
    DATE_SUB('2026-12-19 12:00:00', INTERVAL n MINUTE) AS created_at,
    DATE_SUB('2026-12-19 12:00:00', INTERVAL n MINUTE) AS updated_at
FROM (
    SELECT a.d + b.d * 10 + c.d * 100 + d.d * 1000 + e.d * 10000 AS n
    FROM (SELECT 0 d UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4
          UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9) a
    CROSS JOIN (SELECT 0 d UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4
          UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9) b
    CROSS JOIN (SELECT 0 d UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4
          UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9) c
    CROSS JOIN (SELECT 0 d UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4
          UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9) d
    CROSS JOIN (SELECT 0 d UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4
          UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9) e
) nums;
