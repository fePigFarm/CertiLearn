-- ============================================================================
-- CertiLearn 种子数据 - RBAC 角色与权限
-- ----------------------------------------------------------------------------
-- 依赖：需先执行 seed_admin_user.sql（本脚本把权限授予 id=1 的 admin）
-- 可重复执行：全部使用 INSERT IGNORE，靠唯一索引保证幂等
--
-- 用途：给本地 / 测试环境准备一套完整可用的 RBAC 数据，
--       使 admin 账号登录后能拿到全部考试模块的权限码，
--       供 @PreAuthorize 鉴权联调。
--
-- ⚠️ 生产环境禁止使用本文件：权限应当由管理员在后台按需配置。
-- ============================================================================


-- ============================================================================
-- 一、角色
-- ----------------------------------------------------------------------------
-- code 带 ROLE_ 前缀是 Spring Security 的业界惯例，但对本项目没有实际作用：
--   我们只用 hasAuthority("exam:project:add") 精确匹配权限码，
--   不用 hasRole("ADMIN")（它会自动加 ROLE_ 前缀）。
--   保留前缀是为了符合惯例，方便将来接入其他组件。
--
-- 重要：角色码不会进入 SecurityContext。运行时只放权限码，
--       角色只是「权限的打包箱」，在数据库中体现，不参与判断。
-- ============================================================================
INSERT IGNORE INTO `sys_role` (`id`, `name`, `code`, `description`, `status`, `deleted`)
VALUES (1, '超级管理员', 'ROLE_ADMIN', '拥有系统全部权限，用于本地开发与测试', 'ENABLED', 0);


-- ============================================================================
-- 二、权限
-- ----------------------------------------------------------------------------
-- 编码规则：模块:资源:动作
--   exam : project : add
--   └┬─┘ └───┬───┘ └┬┘
--    │       │      └── 动作 view / add / update / delete
--    │       └───────── 资源 project / subject / year / year-subject / specialty
--    └───────────────── 模块 exam
--
-- 为什么每个资源只有 4 个码而不是 5 个：
--   「查列表」和「查详情」共用一个 view。能看列表却没有看详情的权限，
--   在业务上说不通——列表本身已经展示了信息。需要区分字段可见性时，
--   应该做字段级权限，而不是拆接口。
--
-- type 统一填 API：
--   真正决定安全的是后端 @PreAuthorize 检查。
--   前端的 MENU / BUTTON 只控制显示，用户可以直接调接口绕过，
--   因此前端隐藏按钮不等于安全，后端不校验等于完全没有防护。
--
-- parent_id 填 NULL：
--   该字段用于前端渲染菜单树，后端鉴权只关心 code。当前无真实菜单需求。
--
-- 资源与 Controller 的对应关系（均已核对实际 @RequestMapping）：
--   exam:project      → ExamProjectAdminController      /exam/projects
--   exam:subject      → ExamSubjectAdminController      /exam/subjects
--   exam:year         → ExamProjectYearAdminController  /exam/years
--   exam:year-subject → ExamYearSubjectAdminController  /exam/year-subjects
--   exam:specialty    → ExamSpecialtyAdminController    /exam/specialties
-- ============================================================================

-- ---- 考试项目 --------------------------------------------------------------
INSERT IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `code`, `type`, `path`, `sort`, `status`, `deleted`) VALUES
(1,  NULL, '查看考试项目', 'exam:project:view',   'API', '/exam/projects', 10, 'ENABLED', 0),
(2,  NULL, '新增考试项目', 'exam:project:add',    'API', '/exam/projects', 11, 'ENABLED', 0),
(3,  NULL, '修改考试项目', 'exam:project:update', 'API', '/exam/projects', 12, 'ENABLED', 0),
(4,  NULL, '删除考试项目', 'exam:project:delete', 'API', '/exam/projects', 13, 'ENABLED', 0);

-- ---- 考试科目 --------------------------------------------------------------
INSERT IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `code`, `type`, `path`, `sort`, `status`, `deleted`) VALUES
(5,  NULL, '查看考试科目', 'exam:subject:view',   'API', '/exam/subjects', 20, 'ENABLED', 0),
(6,  NULL, '新增考试科目', 'exam:subject:add',    'API', '/exam/subjects', 21, 'ENABLED', 0),
(7,  NULL, '修改考试科目', 'exam:subject:update', 'API', '/exam/subjects', 22, 'ENABLED', 0),
(8,  NULL, '删除考试科目', 'exam:subject:delete', 'API', '/exam/subjects', 23, 'ENABLED', 0);

-- ---- 考试年度 --------------------------------------------------------------
INSERT IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `code`, `type`, `path`, `sort`, `status`, `deleted`) VALUES
(9,  NULL, '查看考试年度', 'exam:year:view',   'API', '/exam/years', 30, 'ENABLED', 0),
(10, NULL, '新增考试年度', 'exam:year:add',    'API', '/exam/years', 31, 'ENABLED', 0),
(11, NULL, '修改考试年度', 'exam:year:update', 'API', '/exam/years', 32, 'ENABLED', 0),
(12, NULL, '删除考试年度', 'exam:year:delete', 'API', '/exam/years', 33, 'ENABLED', 0);

-- ---- 年度科目 --------------------------------------------------------------
INSERT IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `code`, `type`, `path`, `sort`, `status`, `deleted`) VALUES
(13, NULL, '查看年度科目', 'exam:year-subject:view',   'API', '/exam/year-subjects', 40, 'ENABLED', 0),
(14, NULL, '新增年度科目', 'exam:year-subject:add',    'API', '/exam/year-subjects', 41, 'ENABLED', 0),
(15, NULL, '修改年度科目', 'exam:year-subject:update', 'API', '/exam/year-subjects', 42, 'ENABLED', 0),
(16, NULL, '删除年度科目', 'exam:year-subject:delete', 'API', '/exam/year-subjects', 43, 'ENABLED', 0);

-- ---- 专业方向 --------------------------------------------------------------
INSERT IGNORE INTO `sys_permission` (`id`, `parent_id`, `name`, `code`, `type`, `path`, `sort`, `status`, `deleted`) VALUES
(17, NULL, '查看专业方向', 'exam:specialty:view',   'API', '/exam/specialties', 50, 'ENABLED', 0),
(18, NULL, '新增专业方向', 'exam:specialty:add',    'API', '/exam/specialties', 51, 'ENABLED', 0),
(19, NULL, '修改专业方向', 'exam:specialty:update', 'API', '/exam/specialties', 52, 'ENABLED', 0),
(20, NULL, '删除专业方向', 'exam:specialty:delete', 'API', '/exam/specialties', 53, 'ENABLED', 0);


-- ============================================================================
-- 三、用户 ↔ 角色
-- ----------------------------------------------------------------------------
-- 把 admin（id=1）绑定到超级管理员（id=1）。
-- uk_user_role(user_id, role_id) 保证同一对关系不会重复插入。
-- ============================================================================
INSERT IGNORE INTO `sys_user_role` (`id`, `user_id`, `role_id`)
VALUES (1, 1, 1);


-- ============================================================================
-- 四、角色 ↔ 权限
-- ----------------------------------------------------------------------------
-- 超级管理员显式绑定全部 20 个权限码。
--
-- 为什么不用通配符（如 *:*:*）：
--   通配符需要在 @PreAuthorize 之外额外写判断逻辑，增加复杂度；
--   20 条关联数据量很小，一劳永逸；
--   学习阶段显式优于隐式——能清楚看到「这个角色到底有哪些权限」。
--   等权限数量上百时再考虑通配符方案。
--
-- 这里的 20 条与上面 sys_permission 的 id 1~20 一一对应。
-- ============================================================================
INSERT IGNORE INTO `sys_role_permission` (`id`, `role_id`, `permission_id`) VALUES
(1,  1, 1),  (2,  1, 2),  (3,  1, 3),  (4,  1, 4),   -- 考试项目
(5,  1, 5),  (6,  1, 6),  (7,  1, 7),  (8,  1, 8),   -- 考试科目
(9,  1, 9),  (10, 1, 10), (11, 1, 11), (12, 1, 12),  -- 考试年度
(13, 1, 13), (14, 1, 14), (15, 1, 15), (16, 1, 16),  -- 年度科目
(17, 1, 17), (18, 1, 18), (19, 1, 19), (20, 1, 20);  -- 专业方向


-- ============================================================================
-- 五、校验：手工走一遍五表联查
-- ----------------------------------------------------------------------------
-- 这条查询就是登录时后端要执行的那条：从用户名一路查到权限码列表。
--
-- 三个 WHERE 条件缺一不可：
--   u.deleted = 0 / r.deleted = 0 / p.deleted = 0
--     手写 SQL 不会像 BaseMapper 那样自动追加逻辑删除条件，必须自己写。
--     漏掉会导致「已删除角色的权限仍然生效」。
--   r.status = 'ENABLED' / p.status = 'ENABLED'
--     停用与删除是两件事：记录还在但暂时不生效。
-- ============================================================================
SELECT u.username, r.code AS role_code, p.code AS permission_code
FROM `sys_user` u
         JOIN `sys_user_role` ur ON ur.user_id = u.id
         JOIN `sys_role` r ON r.id = ur.role_id
         JOIN `sys_role_permission` rp ON rp.role_id = r.id
         JOIN `sys_permission` p ON p.id = rp.permission_id
WHERE u.username = 'admin'
  AND u.deleted = 0
  AND r.deleted = 0
  AND p.deleted = 0
  AND r.status = 'ENABLED'
  AND p.status = 'ENABLED'
ORDER BY p.id;
