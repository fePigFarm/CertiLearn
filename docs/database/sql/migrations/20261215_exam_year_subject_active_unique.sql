-- 用途：exam_year_subject 允许逻辑删除后重新添加同一门课到同一年度。
-- MySQL 8；先 USE 目标库，再执行本文件。
-- 可重复执行：每一步先检查当前结构再决定是否执行。
--
-- 背景：
--   原唯一索引 uk_year_subject(project_year_id, subject_id) 不含 deleted，
--   逻辑删除只是把 deleted 置 1，旧行仍占用这个组合键。
--   于是「删掉某年度的某门课，再加回来」会被数据库拒绝，而应用层查重
--   （自动带 deleted = 0）又查不到旧行，报错信息让人困惑。
--
-- 方案：增加虚拟生成列 active_unique
--   未删除 → 1（参与唯一约束）
--   已删除 → NULL（MySQL 唯一索引允许多个 NULL，不占用组合键）
--   直接给 deleted 加进唯一键不行：第二次删除会产生两个 (…,1)，仍然冲突。
--
-- 注意：MySQL DDL 隐式提交，不要放在业务事务内执行。

SET @has_col = (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'exam_year_subject'
      AND COLUMN_NAME = 'active_unique'
);

SET @ddl = IF(@has_col = 0,
    'ALTER TABLE exam_year_subject ADD COLUMN active_unique TINYINT GENERATED ALWAYS AS (CASE WHEN deleted = 0 THEN 1 ELSE NULL END) VIRTUAL COMMENT ''仅未删除记录参与年度科目唯一约束；应用不写入''',
    'DO 0');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 索引列不匹配就重建（可能是旧的两列索引，也可能不存在）
SET @idx_cols = (
    SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX)
    FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'exam_year_subject'
      AND INDEX_NAME = 'uk_year_subject'
);

SET @ddl = CASE
    WHEN @idx_cols = 'project_year_id,subject_id,active_unique' THEN 'DO 0'
    WHEN @idx_cols IS NULL THEN
        'ALTER TABLE exam_year_subject ADD UNIQUE KEY uk_year_subject (project_year_id, subject_id, active_unique)'
    ELSE
        'ALTER TABLE exam_year_subject DROP INDEX uk_year_subject, ADD UNIQUE KEY uk_year_subject (project_year_id, subject_id, active_unique)'
END;
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
