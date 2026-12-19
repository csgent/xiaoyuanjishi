-- 已有数据库升级一次：为在售列表的发布时间倒序、价格升序补充覆盖索引。
-- 新库直接执行 schema.sql 即可，无需再执行本文件。
-- 用法：mysql --default-character-set=utf8mb4 campus_loop < sql/upgrade_item_search_indexes.sql
ALTER TABLE t_item
    ADD INDEX idx_status_deleted_created (status, is_deleted, created_at, id),
    ADD INDEX idx_status_deleted_price (status, is_deleted, price);
