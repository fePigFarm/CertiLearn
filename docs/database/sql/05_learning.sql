-- ============================================================================
-- CertiLearn 05 - 学员、课程权益与学习记录（learning_）
-- ----------------------------------------------------------------------------
-- 依据：docs/database/sqlImage/mermaid-diagram (6).png，以及需求文档 3.5 节
-- 注意：
--   1. product_cart.student_id、order_main.student_id 均指向本文件 learning_student.id
--   2. 课程权益与学习记录是两个独立概念，不合并为一张表
--   3. 不建聚合型的"学员课程表"，学员拥有的课程通过课程权益关联查询
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 学员
-- 学员账号与后台用户（sys_user）分开管理
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `learning_student`
(
    `id`            bigint unsigned NOT NULL COMMENT '学员ID',
    `username`      varchar(50)     NOT NULL COMMENT '登录账号，业务唯一',
    `password_hash` varchar(100)    NOT NULL COMMENT '密码哈希，不存明文',
    `nickname`      varchar(50)              DEFAULT NULL COMMENT '昵称，未填写时可用 username 兜底',
    `name`          varchar(50)              DEFAULT NULL COMMENT '真实姓名',
    `phone`         varchar(20)              DEFAULT NULL COMMENT '手机号',
    `email`         varchar(100)             DEFAULT NULL COMMENT '邮箱',
    `avatar`        varchar(1000)            DEFAULT NULL COMMENT '头像地址',
    `status`        varchar(20)     NOT NULL DEFAULT 'ENABLED' COMMENT '账号状态：ENABLED-正常，DISABLED-禁用',
    `last_login_at` datetime(3)              DEFAULT NULL COMMENT '最近登录时间',
    `created_at`    datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '注册时间',
    `updated_at`    datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    `deleted`       tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_username` (`username`),
    UNIQUE KEY `uk_phone` (`phone`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='学员';

-- ----------------------------------------------------------------------------
-- 课程权益
-- 表示学员对某个课程版本拥有观看资格；购买成功后按订单课程快照发放
--
-- 唯一键设计说明：
--   同一个学员可能通过不同订单获得同一课程版本的权益。
--   按"学员 + 课程版本 + 来源订单"做唯一约束，退款某个订单时只回收该订单产生的权益，
--   不影响其他订单产生的有效权益（满足需求 3.5.1 规则 5）。
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `learning_entitlement`
(
    `id`                bigint unsigned NOT NULL COMMENT '课程权益ID',
    `student_id`        bigint unsigned NOT NULL COMMENT '所属学员ID，指向 learning_student.id',
    `course_version_id` bigint unsigned NOT NULL COMMENT '对应课程版本ID，指向 teaching_course_version.id',
    `source_order_id`   bigint unsigned NOT NULL COMMENT '来源订单ID，指向 order_main.id；退款时按此回收',
    `status`            varchar(20)     NOT NULL DEFAULT 'VALID' COMMENT '权益状态：VALID-有效，REVOKED-已回收',
    `granted_at`        datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '权益发放时间',
    `revoked_at`        datetime(3)              DEFAULT NULL COMMENT '权益回收时间',
    `revoke_reason`     varchar(200)             DEFAULT NULL COMMENT '回收原因，如：订单退款',
    `created_at`        datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    `updated_at`        datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_student_version_order` (`student_id`, `course_version_id`, `source_order_id`),
    KEY `idx_student_status` (`student_id`, `status`),
    KEY `idx_course_version_id` (`course_version_id`),
    KEY `idx_source_order_id` (`source_order_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='课程权益';

-- ----------------------------------------------------------------------------
-- 学习记录
-- 每条记录对应一个学员和一个课时；同一学员对同一课时只保留一条（唯一键保证）
-- 学习记录不因退款删除
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `learning_record`
(
    `id`                  bigint unsigned NOT NULL COMMENT '学习记录ID',
    `student_id`          bigint unsigned NOT NULL COMMENT '所属学员ID，指向 learning_student.id',
    `lesson_id`           bigint unsigned NOT NULL COMMENT '对应课时ID，指向 teaching_lesson.id',
    `last_position`       int             NOT NULL DEFAULT 0 COMMENT '最近播放位置，单位：秒',
    `total_study_duration` int            NOT NULL DEFAULT 0 COMMENT '累计学习时长，单位：秒',
    `is_completed`        tinyint(1)      NOT NULL DEFAULT 0 COMMENT '是否完成：1-已完成（播放达视频总时长 90%），0-未完成',
    `completed_at`        datetime(3)              DEFAULT NULL COMMENT '完成时间',
    `last_study_at`       datetime(3)              DEFAULT NULL COMMENT '最近学习时间',
    `created_at`          datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    `updated_at`          datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_student_lesson` (`student_id`, `lesson_id`),
    KEY `idx_lesson_id` (`lesson_id`),
    KEY `idx_student_last_study` (`student_id`, `last_study_at`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='学习记录';
