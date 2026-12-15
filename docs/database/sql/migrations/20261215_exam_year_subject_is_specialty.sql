-- 用途：exam_year_subject 的 is_required（必考标志）改为 is_specialty（是否专业科目）。
-- MySQL 8；先 USE 目标库，再执行本文件。
-- 可重复执行：改名只在旧列存在、新列不存在时进行。
--
-- 背景：
--   原型的 T05 页面有「必考科目」复选框，但职业资格考试的所有科目本身就是必考
--   （不打算考过就不会买课），该字段在样例数据里恒为 true，从未表达有效信息。
--   真正需要区分的是「公共科目 / 专业科目」，因此把该列改语义并改名。
--
-- 数据影响：
--   原列取值 1（=公共科目）在新语义下应表示「非专业科目」，即 0；
--   原列取值 0（=专业科目）在新语义下应表示「专业科目」，即 1。
--   两者的业务含义正好相反，所以改名后必须翻转取值。
--   本脚本用 1 - is_required 完成转换。
--
-- 注意：MySQL DDL 隐式提交，不要放在业务事务里执行。

SET @has_old = (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'exam_year_subject'
      AND COLUMN_NAME = 'is_required'
);
SET @has_new = (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'exam_year_subject'
      AND COLUMN_NAME = 'is_specialty'
);

-- 第一步：新增新列（默认 0），旧列存在时才做
SET @ddl = IF(@has_old = 1 AND @has_new = 0,
    'ALTER TABLE exam_year_subject ADD COLUMN is_specialty TINYINT(1) NOT NULL DEFAULT 0 COMMENT ''科目分类：1-专业科目，0-公共科目'' AFTER sort',
    'DO 0');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 第二步：翻转取值搬迁数据。只在两列同时存在时执行，避免重复跑时二次翻转
SET @has_new = (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'exam_year_subject'
      AND COLUMN_NAME = 'is_specialty'
);
SET @ddl = IF(@has_old = 1 AND @has_new = 1,
    'UPDATE exam_year_subject SET is_specialty = 1 - is_required',
    'DO 0');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 第三步：删除旧列
SET @ddl = IF(@has_old = 1,
    'ALTER TABLE exam_year_subject DROP COLUMN is_required',
    'DO 0');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
