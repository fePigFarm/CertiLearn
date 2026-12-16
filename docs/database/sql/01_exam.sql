-- ============================================================================
-- CertiLearn 01 - 考试体系（exam_）
-- ----------------------------------------------------------------------------
-- 依据：docs/database/sqlImage/mermaid-diagram (1).png
-- 约定：
--   1. 表名 / 字段名 snake_case，表名带业务域前缀
--   2. 不使用物理外键，关联关系由应用层保证
--   3. status 类字段使用 varchar 枚举值，取值写在字段注释中
--   4. 运营维护类表额外带 created_by / updated_by
--   5. 所有业务表带 created_at / updated_at / deleted（逻辑删除）
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 考试项目
-- 一个考试项目可以有多个考试年度，也可以有多个考试科目
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `exam_project`
(
    `id`          bigint unsigned NOT NULL COMMENT '考试项目ID',
    `name`        varchar(100)    NOT NULL COMMENT '考试项目名称，如：一级建造师',
    `code`        varchar(50)              DEFAULT NULL COMMENT '考试项目编码，业务唯一',
    `description` varchar(500)             DEFAULT NULL COMMENT '考试项目描述',
    `main_year`   int                      DEFAULT NULL COMMENT '主推年度（展示语义）：决定默认向用户展示哪一年的内容，不表示课程内容实际编制年度；如：2026',
    `sort`        int             NOT NULL DEFAULT 0 COMMENT '排序值，越小越靠前',
    `status`      varchar(20)     NOT NULL DEFAULT 'ENABLED' COMMENT '展示状态：ENABLED-启用，DISABLED-停用',
    `created_by`  bigint unsigned          DEFAULT NULL COMMENT '创建人，指向 sys_user.id',
    `updated_by`  bigint unsigned          DEFAULT NULL COMMENT '更新人，指向 sys_user.id',
    `created_at`  datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    `updated_at`  datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    `deleted`     tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_code` (`code`),
    KEY `idx_status_sort` (`status`, `sort`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='考试项目';

-- ----------------------------------------------------------------------------
-- 项目考试年度
-- 描述某考试项目在某一年度的考试安排
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `exam_project_year`
(
    `id`                bigint unsigned NOT NULL COMMENT '项目考试年度ID',
    `project_id`        bigint unsigned NOT NULL COMMENT '所属考试项目ID，指向 exam_project.id',
    `exam_year`         int             NOT NULL COMMENT '考试年度，如：2026',
    `enrollment_status` varchar(20)     NOT NULL DEFAULT 'NOT_STARTED' COMMENT '报名状态：NOT_STARTED-未开始，IN_PROGRESS-进行中，FINISHED-已结束',
    `description`       varchar(500)             DEFAULT NULL COMMENT '年度说明',
    `display_status`    varchar(20)     NOT NULL DEFAULT 'ENABLED' COMMENT '展示状态：ENABLED-展示，DISABLED-隐藏',
    `created_by`        bigint unsigned          DEFAULT NULL COMMENT '创建人，指向 sys_user.id',
    `updated_by`        bigint unsigned          DEFAULT NULL COMMENT '更新人，指向 sys_user.id',
    `created_at`        datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    `updated_at`        datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    `deleted`           tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    `active_unique`     tinyint GENERATED ALWAYS AS (CASE WHEN `deleted` = 0 THEN 1 ELSE NULL END) VIRTUAL
                        COMMENT '仅未删除记录参与年度唯一约束；应用不写入',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_project_year` (`project_id`, `exam_year`, `active_unique`),
    KEY `idx_exam_year` (`exam_year`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='项目考试年度';

-- ----------------------------------------------------------------------------
-- 考试科目
-- 科目独立管理，不直接归属某个年度；与年度的关系通过 exam_year_subject 建立
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `exam_subject`
(
    `id`          bigint unsigned NOT NULL COMMENT '考试科目ID',
    `project_id`  bigint unsigned NOT NULL COMMENT '所属考试项目ID，指向 exam_project.id',
    `name`        varchar(100)    NOT NULL COMMENT '科目名称',
    `code`        varchar(50)              DEFAULT NULL COMMENT '科目编码，同一项目内唯一',
    `description` varchar(500)             DEFAULT NULL COMMENT '科目描述',
    `status`      varchar(20)     NOT NULL DEFAULT 'ENABLED' COMMENT '展示状态：ENABLED-启用，DISABLED-停用',
    `created_by`  bigint unsigned          DEFAULT NULL COMMENT '创建人，指向 sys_user.id',
    `updated_by`  bigint unsigned          DEFAULT NULL COMMENT '更新人，指向 sys_user.id',
    `created_at`  datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    `updated_at`  datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    `deleted`     tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_project_code` (`project_id`, `code`),
    KEY `idx_project_id` (`project_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='考试科目';

-- ----------------------------------------------------------------------------
-- 年度科目
-- 表示某考试项目在某一年度实际开考的科目，保存当年科目名称快照
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `exam_year_subject`
(
    `id`              bigint unsigned NOT NULL COMMENT '年度科目ID',
    `project_year_id` bigint unsigned NOT NULL COMMENT '所属项目考试年度ID，指向 exam_project_year.id',
    `subject_id`      bigint unsigned NOT NULL COMMENT '关联考试科目ID，指向 exam_subject.id',
    `name_snapshot`   varchar(100)    NOT NULL COMMENT '当年科目名称快照，官方改名时历史年度不受影响',
    `sort`            int             NOT NULL DEFAULT 0 COMMENT '排序值，越小越靠前',
    `is_specialty`    tinyint(1)      NOT NULL DEFAULT 0 COMMENT '科目分类：1-专业科目，0-公共科目',
    `description`     varchar(500)             DEFAULT NULL COMMENT '本年度科目说明',
    `status`          varchar(20)     NOT NULL DEFAULT 'ENABLED' COMMENT '展示状态：ENABLED-启用，DISABLED-停用',
    `created_by`      bigint unsigned          DEFAULT NULL COMMENT '创建人，指向 sys_user.id',
    `updated_by`      bigint unsigned          DEFAULT NULL COMMENT '更新人，指向 sys_user.id',
    `created_at`      datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    `updated_at`      datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    `deleted`         tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    `active_unique`   tinyint GENERATED ALWAYS AS (CASE WHEN `deleted` = 0 THEN 1 ELSE NULL END) VIRTUAL
                      COMMENT '仅未删除记录参与年度科目唯一约束；应用不写入',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_year_subject` (`project_year_id`, `subject_id`, `active_unique`),
    KEY `idx_subject_id` (`subject_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='年度科目';

-- ----------------------------------------------------------------------------
-- 专业
-- 专业属于年度科目，用于描述专业科目的适用范围
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `exam_specialty`
(
    `id`              bigint unsigned NOT NULL COMMENT '专业ID',
    `year_subject_id` bigint unsigned NOT NULL COMMENT '所属年度科目ID，指向 exam_year_subject.id',
    `name`            varchar(100)    NOT NULL COMMENT '专业名称',
    `code`            varchar(50)              DEFAULT NULL COMMENT '专业编码，同一科目内唯一',
    `status`          varchar(20)     NOT NULL DEFAULT 'ENABLED' COMMENT '展示状态：ENABLED-启用，DISABLED-停用',
    `created_by`      bigint unsigned          DEFAULT NULL COMMENT '创建人，指向 sys_user.id',
    `updated_by`      bigint unsigned          DEFAULT NULL COMMENT '更新人，指向 sys_user.id',
    `created_at`      datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    `updated_at`      datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    `deleted`         tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    `active_unique`   tinyint GENERATED ALWAYS AS (CASE WHEN `deleted` = 0 THEN 1 ELSE NULL END) VIRTUAL
                      COMMENT '仅未删除记录参与专业唯一约束；应用不写入',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_subject_code` (`year_subject_id`, `code`, `active_unique`),
    KEY `idx_year_subject_id` (`year_subject_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='专业';
