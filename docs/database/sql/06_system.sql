-- ============================================================================
-- CertiLearn 06 - 后台账号与 RBAC（sys_）
-- ----------------------------------------------------------------------------
-- 依据：docs/database/sqlImage/mermaid-diagram (7).png
-- 关系：用户 --多对多-- 角色 --多对多-- 权限（RBAC）
-- 权限类型支持菜单 / 按钮 / 接口
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 后台用户
-- 与学员账号（learning_student）完全分开
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_user`
(
    `id`            bigint unsigned NOT NULL COMMENT '后台用户ID',
    `username`      varchar(50)     NOT NULL COMMENT '登录账号，业务唯一',
    `password_hash` varchar(100)    NOT NULL COMMENT '密码哈希，不存明文',
    `nickname`      varchar(50)              DEFAULT NULL COMMENT '昵称 / 显示名',
    `phone`         varchar(20)              DEFAULT NULL COMMENT '手机号',
    `email`         varchar(100)             DEFAULT NULL COMMENT '邮箱',
    `avatar`        varchar(1000)            DEFAULT NULL COMMENT '头像相对路径，如 avatar/2026/12/xxx.jpg',
    `status`        varchar(20)     NOT NULL DEFAULT 'ENABLED' COMMENT '账号状态：ENABLED-正常，DISABLED-禁用',
    `last_login_at` datetime(3)              DEFAULT NULL COMMENT '最近登录时间',
    `created_by`    bigint unsigned          DEFAULT NULL COMMENT '创建人，指向 sys_user.id',
    `updated_by`    bigint unsigned          DEFAULT NULL COMMENT '更新人，指向 sys_user.id',
    `created_at`    datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    `updated_at`    datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    `deleted`       tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_username` (`username`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='后台用户';

-- ----------------------------------------------------------------------------
-- 角色
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_role`
(
    `id`          bigint unsigned NOT NULL COMMENT '角色ID',
    `name`        varchar(50)     NOT NULL COMMENT '角色名称，如：平台管理员',
    `code`        varchar(50)     NOT NULL COMMENT '角色编码，如：ROLE_ADMIN，业务唯一',
    `description` varchar(500)             DEFAULT NULL COMMENT '角色说明',
    `status`      varchar(20)     NOT NULL DEFAULT 'ENABLED' COMMENT '角色状态：ENABLED-启用，DISABLED-停用',
    `created_by`  bigint unsigned          DEFAULT NULL COMMENT '创建人，指向 sys_user.id',
    `updated_by`  bigint unsigned          DEFAULT NULL COMMENT '更新人，指向 sys_user.id',
    `created_at`  datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    `updated_at`  datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    `deleted`     tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_code` (`code`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='角色';

-- ----------------------------------------------------------------------------
-- 权限
-- 权限资源包括菜单、按钮、接口
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_permission`
(
    `id`          bigint unsigned NOT NULL COMMENT '权限ID',
    `parent_id`   bigint unsigned          DEFAULT NULL COMMENT '父权限ID，指向 sys_permission.id；顶级为 NULL',
    `name`        varchar(50)     NOT NULL COMMENT '权限名称',
    `code`        varchar(100)    NOT NULL COMMENT '权限编码，如：sys:user:add，业务唯一',
    `type`        varchar(20)     NOT NULL COMMENT '权限类型：MENU-菜单，BUTTON-按钮，API-接口',
    `path`        varchar(200)             DEFAULT NULL COMMENT '菜单路由或接口路径',
    `sort`        int             NOT NULL DEFAULT 0 COMMENT '排序值，越小越靠前',
    `status`      varchar(20)     NOT NULL DEFAULT 'ENABLED' COMMENT '权限状态：ENABLED-启用，DISABLED-停用',
    `created_by`  bigint unsigned          DEFAULT NULL COMMENT '创建人，指向 sys_user.id',
    `updated_by`  bigint unsigned          DEFAULT NULL COMMENT '更新人，指向 sys_user.id',
    `created_at`  datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    `updated_at`  datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    `deleted`     tinyint         NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_code` (`code`),
    KEY `idx_parent_sort` (`parent_id`, `sort`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='权限';

-- ----------------------------------------------------------------------------
-- 用户角色关联
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_user_role`
(
    `id`         bigint unsigned NOT NULL COMMENT '关联ID',
    `user_id`    bigint unsigned NOT NULL COMMENT '后台用户ID，指向 sys_user.id',
    `role_id`    bigint unsigned NOT NULL COMMENT '角色ID，指向 sys_role.id',
    `created_by` bigint unsigned          DEFAULT NULL COMMENT '创建人，指向 sys_user.id；由审计拦截器填充',
    `created_at` datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_role` (`user_id`, `role_id`),
    KEY `idx_role_id` (`role_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='用户角色关联';

-- ----------------------------------------------------------------------------
-- 角色权限关联
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_role_permission`
(
    `id`            bigint unsigned NOT NULL COMMENT '关联ID',
    `role_id`       bigint unsigned NOT NULL COMMENT '角色ID，指向 sys_role.id',
    `permission_id` bigint unsigned NOT NULL COMMENT '权限ID，指向 sys_permission.id',
    `created_by`    bigint unsigned          DEFAULT NULL COMMENT '创建人，指向 sys_user.id；由审计拦截器填充',
    `created_at`    datetime(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_role_permission` (`role_id`, `permission_id`),
    KEY `idx_permission_id` (`permission_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='角色权限关联';
