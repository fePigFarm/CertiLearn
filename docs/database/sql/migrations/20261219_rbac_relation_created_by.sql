-- 用途：给两张 RBAC 关联表补充 created_by 审计字段。
-- MySQL 8；先 USE 目标库，再执行本文件。
-- 可重复执行：先检查列是否存在再决定是否 ALTER。
--
-- 适用范围：
--   ⚠️ 仅用于【已存在的旧库】升级。
--   新建库直接执行 06_system.sql 即可，建表语句已包含 created_by 列，
--   无需再跑本脚本。
--
-- 背景：
--   sys_user_role 和 sys_role_permission 最初只有 created_at（数据库默认值填充），
--   没有 created_by。导致「谁给这个用户分配的角色」「谁给这个角色授的权限」
--   这类审计问题无法追溯。
--
-- 为什么需要这个字段：
--   权限变更是高风险操作。出问题时需要能回答「是谁在什么时候改的」，
--   只有时间没有操作人，追溯链条是断的。
--
-- 为什么不用 updated_by：
--   关联表是「全删重建」的写入模式（见 SysRoleServiceImpl），
--   一条记录要么存在要么被删，不存在「更新」语义。
--   每次重建时 created_by 记录的就是本次操作人。
--
-- 注意：MySQL DDL 隐式提交，不要放在业务事务内执行。

SET @has_col = (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'sys_user_role'
      AND COLUMN_NAME = 'created_by'
);

SET @ddl = IF(@has_col = 0,
    'ALTER TABLE sys_user_role ADD COLUMN created_by BIGINT UNSIGNED NULL COMMENT ''创建人，指向 sys_user.id'' AFTER role_id',
    'DO 0');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @has_col = (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'sys_role_permission'
      AND COLUMN_NAME = 'created_by'
);

SET @ddl = IF(@has_col = 0,
    'ALTER TABLE sys_role_permission ADD COLUMN created_by BIGINT UNSIGNED NULL COMMENT ''创建人，指向 sys_user.id'' AFTER permission_id',
    'DO 0');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 校验：两张表都应有 created_by 列
SELECT TABLE_NAME, COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME IN ('sys_user_role', 'sys_role_permission')
  AND COLUMN_NAME = 'created_by'
ORDER BY TABLE_NAME;
