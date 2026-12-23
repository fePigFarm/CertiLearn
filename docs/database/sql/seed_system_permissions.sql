-- ============================================================================
-- CertiLearn 种子数据 - 系统管理权限
-- ----------------------------------------------------------------------------
-- 依赖：需先执行 seed_rbac.sql（角色 id=1 为超级管理员）
-- 可重复执行：使用 INSERT IGNORE，靠 uk_code 唯一索引保证幂等
--
-- 用途：为「系统管理」模块（用户/角色/权限）补充权限码。
--       seed_rbac.sql 只覆盖了考试体系，本脚本补齐 RBAC 自身的管理权限。
--
-- ⚠️ 生产环境执行前请确认：这些权限应当由 DBA 按实际角色规划分配，
--    而不是统一授给超级管理员。
-- ============================================================================


-- ============================================================================
-- 一、系统管理权限
-- ----------------------------------------------------------------------------
-- ID 从 21 开始，接在 seed_rbac.sql 的 1~20 之后。
--
-- 编码规则与考试体系一致：模块:资源:动作
--   system : user : view
--   └──┬─┘  └─┬─┘  └┬┘
--      │      │     └── 动作 view / add / update / delete
--      │      └──────── 资源 user / role / permission
--      └─────────────── 模块 system
--
-- 为什么权限（permission）只有 view 没有增删改：
--   权限码是开发时写在代码里的（@PreAuthorize），运营改数据库不会改代码。
--   让运营增删权限码，结果是「数据库里有但代码不认」的失效状态。
--   所以权限是随代码发布变更的只读数据。
--
-- 为什么用户/角色要区分 add/update/delete：
--   这三个操作的风险差异很大：
--     查看用户 → 低风险，可以给多数后台账号
--     删除用户 → 高风险，应只给管理员
--   合并成一个 system:user:manage 会丧失这种区分能力。
-- ============================================================================

INSERT IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `code`, `type`, `path`, `sort`, `status`, `deleted`) VALUES
-- ---- 用户管理 ----
(21, NULL, '查看用户', 'system:user:view',   'API', '/system/users', 60, 'ENABLED', 0),
(22, NULL, '新增用户', 'system:user:add',    'API', '/system/users', 61, 'ENABLED', 0),
(23, NULL, '修改用户', 'system:user:update', 'API', '/system/users', 62, 'ENABLED', 0),
(24, NULL, '删除用户', 'system:user:delete', 'API', '/system/users', 63, 'ENABLED', 0),

-- ---- 角色管理 ----
(25, NULL, '查看角色', 'system:role:view',   'API', '/system/roles', 70, 'ENABLED', 0),
(26, NULL, '新增角色', 'system:role:add',    'API', '/system/roles', 71, 'ENABLED', 0),
(27, NULL, '修改角色', 'system:role:update', 'API', '/system/roles', 72, 'ENABLED', 0),
(28, NULL, '删除角色', 'system:role:delete', 'API', '/system/roles', 73, 'ENABLED', 0),

-- ---- 权限查看（只读）----
(29, NULL, '查看权限', 'system:permission:view', 'API', '/system/permissions', 80, 'ENABLED', 0),

-- ---- 操作日志（只读）----
(30, NULL, '查看操作日志', 'system:operation-log:view', 'API', '/system/operation-logs', 90, 'ENABLED', 0),

-- ---- 教学体系：讲师 ----
(31, NULL, '查看讲师', 'teaching:teacher:view',   'API', '/teaching/teachers', 100, 'ENABLED', 0),
(32, NULL, '新增讲师', 'teaching:teacher:add',    'API', '/teaching/teachers', 101, 'ENABLED', 0),
(33, NULL, '修改讲师', 'teaching:teacher:update', 'API', '/teaching/teachers', 102, 'ENABLED', 0),
(34, NULL, '删除讲师', 'teaching:teacher:delete', 'API', '/teaching/teachers', 103, 'ENABLED', 0);


-- ============================================================================
-- 二、授予超级管理员
-- ----------------------------------------------------------------------------
-- 关联记录 ID 从 21 开始，接在 seed_rbac.sql 的 1~20 之后。
-- ============================================================================

INSERT IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES
(21, 1, 21), (22, 1, 22), (23, 1, 23),
(24, 1, 24), (25, 1, 25), (26, 1, 26),
(27, 1, 27), (28, 1, 28), (29, 1, 29),
(30, 1, 30),
(31, 1, 31), (32, 1, 32), (33, 1, 33), (34, 1, 34);


-- ============================================================================
-- 三、校验
-- ----------------------------------------------------------------------------
-- 期望结果：admin 拥有 34 个权限码（原 20 个 + 新增 9 个 + 操作日志 1 个 + 讲师 4 个）
-- ============================================================================
SELECT u.username, COUNT(p.code) AS permission_count
FROM `sys_user` u
         JOIN `sys_user_role` ur ON ur.user_id = u.id
         JOIN `sys_role` r ON r.id = ur.role_id
         JOIN `sys_role_permission` rp ON rp.role_id = r.id
         JOIN `sys_permission` p ON p.id = rp.permission_id
WHERE u.username = 'admin'
  AND u.deleted = 0 AND r.deleted = 0 AND p.deleted = 0
  AND r.status = 'ENABLED' AND p.status = 'ENABLED'
GROUP BY u.username;

-- 列出新增的 system:* 权限
SELECT id, code, name FROM `sys_permission`
WHERE code LIKE 'system:%' AND deleted = 0
ORDER BY id;
