-- 用途：已建库的 exam_project_year 允许逻辑删除后重新创建同项目同年度。
-- MySQL 8；先 USE 目标库，再执行本文件。不会修改/删除现有业务行。
-- MySQL DDL 会隐式提交，请不要放在业务事务内执行。
-- 可重复执行：每一步检查实际结构，失败后可修复原因再重跑。

SET @year_has_active_column = (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'exam_project_year'
      AND COLUMN_NAME = 'active_unique'
);
SET @year_ddl = IF(@year_has_active_column = 0,
    'ALTER TABLE exam_project_year ADD COLUMN active_unique TINYINT GENERATED ALWAYS AS (CASE WHEN deleted = 0 THEN 1 ELSE NULL END) VIRTUAL COMMENT ''仅未删除记录参与年度唯一约束；应用不写入''',
    'DO 0');
PREPARE year_stmt FROM @year_ddl;
EXECUTE year_stmt;
DEALLOCATE PREPARE year_stmt;

SET @year_index_columns = (
    SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX)
    FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'exam_project_year'
      AND INDEX_NAME = 'uk_project_year'
);
SET @year_ddl = CASE
    WHEN @year_index_columns = 'project_id,exam_year,active_unique' THEN 'DO 0'
    WHEN @year_index_columns IS NULL THEN
        'ALTER TABLE exam_project_year ADD UNIQUE KEY uk_project_year (project_id, exam_year, active_unique)'
    ELSE
        'ALTER TABLE exam_project_year DROP INDEX uk_project_year, ADD UNIQUE KEY uk_project_year (project_id, exam_year, active_unique)'
END;
PREPARE year_stmt FROM @year_ddl;
EXECUTE year_stmt;
DEALLOCATE PREPARE year_stmt;
