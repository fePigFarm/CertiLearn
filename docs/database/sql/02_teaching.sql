-- ============================================================================
-- CertiLearn 02 - 教学体系（teaching_）
-- ----------------------------------------------------------------------------
-- 依据：docs/database/sqlImage/mermaid-diagram (3).png
-- 层级：课程 → 课程版本 → 章节 → 课时
-- 约定同 01_exam.sql：无物理外键、status 用 varchar、统一通用字段
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 讲师
-- 讲师是教学业务档案，V1.0 不建讲师登录账号
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `teaching_teacher`
(
    `id`               bigint unsigned NOT NULL COMMENT '讲师ID',
    `name`             varchar(50)     NOT NULL COMMENT '讲师姓名',
    `cooperation_type` varchar(20)     NOT NULL DEFAULT 'INTERNAL' COMMENT '合作类型：INTERNAL-自营，EXTERNAL-外部合作',
    `introduction`     varchar(1000)            DEFAULT NULL COMMENT '讲师简介',
    `expertise`        varchar(200)             DEFAULT NULL COMMENT '擅长领域',
    `status`           varchar(20)     NOT NULL DEFAULT 'ENABLED' COMMENT '讲师状态：ENABLED-启用，DISABLED-停用',
    `created_by`       bigint unsigned          DEFAULT NULL COMMENT '创建人，指向 sys_user.id',
    `updated_by`       bigint unsigned          DEFAULT NULL COMMENT '更新人，指向 sys_user.id',
    `created_at`       datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    `updated_at`       datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    `deleted`          tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    KEY `idx_status` (`status`),
    KEY `idx_name` (`name`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='讲师';

-- ----------------------------------------------------------------------------
-- 课程
-- 一个讲师可以负责多门课程，每门课程只有一个负责讲师
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `teaching_course`
(
    `id`                        bigint unsigned NOT NULL COMMENT '课程ID',
    `teacher_id`                bigint unsigned NOT NULL COMMENT '负责讲师ID，指向 teaching_teacher.id',
    `name`                      varchar(200)    NOT NULL COMMENT '课程名称',
    `source_type`               varchar(20)     NOT NULL DEFAULT 'INTERNAL' COMMENT '课程来源：INTERNAL-自营，EXTERNAL-外部合作',
    `cooperation_agreement`     varchar(200)             DEFAULT NULL COMMENT '合作协议引用，外部合作课程使用',
    `maintenance_responsibility` varchar(200)            DEFAULT NULL COMMENT '维护责任说明',
    `status`                    varchar(20)     NOT NULL DEFAULT 'DRAFT' COMMENT '课程状态：DRAFT-草稿，PUBLISHED-已上架，OFFLINE-已下架',
    `description`               varchar(1000)            DEFAULT NULL COMMENT '课程简介',
    `created_by`                bigint unsigned          DEFAULT NULL COMMENT '创建人，指向 sys_user.id',
    `updated_by`                bigint unsigned          DEFAULT NULL COMMENT '更新人，指向 sys_user.id',
    `created_at`                datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    `updated_at`                datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    `deleted`                   tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    KEY `idx_teacher_id` (`teacher_id`),
    KEY `idx_status` (`status`),
    KEY `idx_name` (`name`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='课程';

-- ----------------------------------------------------------------------------
-- 课程版本
-- 课程与版本分开管理：一门课程可有多个版本，版本是实际可销售、可学习的内容
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `teaching_course_version`
(
    `id`          bigint unsigned NOT NULL COMMENT '课程版本ID',
    `course_id`   bigint unsigned NOT NULL COMMENT '所属课程ID，指向 teaching_course.id',
    `name`        varchar(200)    NOT NULL COMMENT '课程版本名称，如：2026 版',
    `description` varchar(1000)            DEFAULT NULL COMMENT '版本说明',
    `status`      varchar(20)     NOT NULL DEFAULT 'DRAFT' COMMENT '版本状态：DRAFT-草稿，PUBLISHED-已发布，OFFLINE-已下架',
    `created_by`  bigint unsigned          DEFAULT NULL COMMENT '创建人，指向 sys_user.id',
    `updated_by`  bigint unsigned          DEFAULT NULL COMMENT '更新人，指向 sys_user.id',
    `created_at`  datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    `updated_at`  datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    `deleted`     tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    KEY `idx_course_id` (`course_id`),
    KEY `idx_status` (`status`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='课程版本';

-- ----------------------------------------------------------------------------
-- 课程版本年度科目关联
-- 课程版本与年度科目多对多：一个版本可适用多个年度科目，一个年度科目可对应多个版本
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `teaching_course_version_subject`
(
    `id`                bigint unsigned NOT NULL COMMENT '关联ID',
    `course_version_id` bigint unsigned NOT NULL COMMENT '课程版本ID，指向 teaching_course_version.id',
    `year_subject_id`   bigint unsigned NOT NULL COMMENT '年度科目ID，指向 exam_year_subject.id',
    `created_by`        bigint unsigned          DEFAULT NULL COMMENT '创建人，指向 sys_user.id',
    `created_at`        datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    `deleted`           tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_version_year_subject` (`course_version_id`, `year_subject_id`),
    KEY `idx_year_subject_id` (`year_subject_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='课程版本年度科目关联';

-- ----------------------------------------------------------------------------
-- 章节
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `teaching_chapter`
(
    `id`                bigint unsigned NOT NULL COMMENT '章节ID',
    `course_version_id` bigint unsigned NOT NULL COMMENT '所属课程版本ID，指向 teaching_course_version.id',
    `name`              varchar(200)    NOT NULL COMMENT '章节名称',
    `sort`              int             NOT NULL DEFAULT 0 COMMENT '章节排序，越小越靠前',
    `status`            varchar(20)     NOT NULL DEFAULT 'ENABLED' COMMENT '章节状态：ENABLED-启用，DISABLED-停用',
    `created_by`        bigint unsigned          DEFAULT NULL COMMENT '创建人，指向 sys_user.id',
    `updated_by`        bigint unsigned          DEFAULT NULL COMMENT '更新人，指向 sys_user.id',
    `created_at`        datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    `updated_at`        datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    `deleted`           tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    KEY `idx_version_sort` (`course_version_id`, `sort`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='章节';

-- ----------------------------------------------------------------------------
-- 课时
-- 课时关联视频资源；同一视频资源允许被多个课时引用
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `teaching_lesson`
(
    `id`         bigint unsigned NOT NULL COMMENT '课时ID',
    `chapter_id` bigint unsigned NOT NULL COMMENT '所属章节ID，指向 teaching_chapter.id',
    `video_id`   bigint unsigned          DEFAULT NULL COMMENT '关联视频资源ID，指向 teaching_video_resource.id；允许为空，便于先建课时后传视频',
    `name`       varchar(200)    NOT NULL COMMENT '课时名称',
    `sort`       int             NOT NULL DEFAULT 0 COMMENT '课时排序，越小越靠前',
    `status`     varchar(20)     NOT NULL DEFAULT 'ENABLED' COMMENT '课时状态：ENABLED-启用，DISABLED-停用',
    `created_by` bigint unsigned          DEFAULT NULL COMMENT '创建人，指向 sys_user.id',
    `updated_by` bigint unsigned          DEFAULT NULL COMMENT '更新人，指向 sys_user.id',
    `created_at` datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    `updated_at` datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    `deleted`    tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    KEY `idx_chapter_sort` (`chapter_id`, `sort`),
    KEY `idx_video_id` (`video_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='课时';

-- ----------------------------------------------------------------------------
-- 视频资源
-- V1.0 只支持视频课程
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `teaching_video_resource`
(
    `id`         bigint unsigned NOT NULL COMMENT '视频资源ID',
    `name`       varchar(200)    NOT NULL COMMENT '视频名称',
    `object_key` varchar(500)             DEFAULT NULL COMMENT '对象存储标识，如 OSS 的 objectKey',
    `url`        varchar(1000)            DEFAULT NULL COMMENT '视频访问地址',
    `format`     varchar(20)              DEFAULT NULL COMMENT '视频格式，如 mp4 / m3u8',
    `duration`   int                      DEFAULT NULL COMMENT '视频时长，单位：秒',
    `size`       bigint                   DEFAULT NULL COMMENT '视频文件大小，单位：字节',
    `cover`      varchar(1000)            DEFAULT NULL COMMENT '视频封面地址',
    `width`      int                      DEFAULT NULL COMMENT '视频宽度，单位：像素',
    `height`     int                      DEFAULT NULL COMMENT '视频高度，单位：像素',
    `status`     varchar(20)     NOT NULL DEFAULT 'UPLOADING' COMMENT '资源状态：UPLOADING-上传中，READY-可用，FAILED-上传失败',
    `created_by` bigint unsigned          DEFAULT NULL COMMENT '创建人，指向 sys_user.id',
    `updated_by` bigint unsigned          DEFAULT NULL COMMENT '更新人，指向 sys_user.id',
    `created_at` datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    `updated_at` datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    `deleted`    tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    KEY `idx_status` (`status`),
    KEY `idx_name` (`name`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='视频资源';
