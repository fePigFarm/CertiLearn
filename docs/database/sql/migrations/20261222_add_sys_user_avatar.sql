-- 用途：给 sys_user 补充 avatar 字段，用于存放用户头像的相对路径。
-- MySQL 8；先 USE 目标库，再执行本文件。
-- 可重复执行：先检查列是否存在再决定是否 ALTER。
--
-- 适用范围：
--   ⚠️ 仅用于【已存在的旧库】升级。
--   新建库请同步修改 06_system.sql 的建表语句（本迁移执行完后，
--   06_system.sql 也应补上该列，保证全量脚本与增量脚本一致）。
--
-- 为什么需要这个字段：
--   后台用户目前只有 nickname，没有头像。文件上传模块需要第一个落地点。
--
-- 为什么类型是 varchar(1000) 而不是 varchar(255)：
--   与 learning_student.avatar 保持一致。现在存的是相对路径（几十字符），
--   但将来接入对象存储后可能变成较长的 URL，预留空间避免再次改表。
--
-- 为什么允许 NULL：
--   存量用户没有头像。用 NULL 表示"未设置"，前端据此显示默认头像。
--   不要用空字符串，NULL 和 '' 语义不同，前端判断会多一层。
--
-- 为什么存相对路径而不是完整 URL：
--   换服务器、换域名、换存储（本地→OSS）时，完整 URL 全部失效。
--   相对路径只描述"文件在哪"，前缀由后端按环境拼。
--
-- 注意：MySQL DDL 隐式提交，不要放在业务事务内执行。

SET @has_col = (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'sys_user'
      AND COLUMN_NAME = 'avatar'
);

SET @ddl = IF(@has_col = 0,
    'ALTER TABLE sys_user ADD COLUMN avatar VARCHAR(1000) NULL COMMENT ''头像相对路径，如 avatar/2026/12/xxx.jpg'' AFTER email',
    'DO 0');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 校验：应能看到 avatar 列，位置在 email 之后
SELECT COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE, COLUMN_COMMENT
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME = 'sys_user'
  AND COLUMN_NAME = 'avatar';
