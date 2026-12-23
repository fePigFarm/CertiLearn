/**
 * 权限码常量。
 *
 * <h3>为什么需要这个文件</h3>
 * <p>{@code hasPermission('exam:project:add')} 里的字符串是精确匹配：
 * 大小写、冒号错一个字符就永远匹配不上，而且<b>不报错、不警告，只是静默拒绝</b>。
 * 用常量后拼错会编译报错。</p>
 *
 * <h3>必须与后端保持一致</h3>
 * <p>本文件的值必须与后端 {@code PermissionCodes.java} 和数据库
 * {@code sys_permission.code} 完全一致。改任何一处都要同步另外两处。</p>
 *
 * <h3>命名规则：模块:资源:动作</h3>
 * <pre>
 * exam : project : add
 * └─┬─┘ └───┬───┘ └┬┘
 *   │       │      └── 动作 view / add / update / delete
 *   │       └───────── 资源
 *   └───────────────── 模块
 * </pre>
 *
 * <h3>为什么用 as const</h3>
 * <p>让 TypeScript 推断出字面量类型而不是 {@code string}，这样
 * {@code PermissionCode} 是联合类型，写错时编辑器能提示可选值。</p>
 */

export const PERMISSIONS = {
  // ---- 考试项目 ----
  PROJECT_VIEW: 'exam:project:view',
  PROJECT_ADD: 'exam:project:add',
  PROJECT_UPDATE: 'exam:project:update',
  PROJECT_DELETE: 'exam:project:delete',

  // ---- 考试科目 ----
  SUBJECT_VIEW: 'exam:subject:view',
  SUBJECT_ADD: 'exam:subject:add',
  SUBJECT_UPDATE: 'exam:subject:update',
  SUBJECT_DELETE: 'exam:subject:delete',

  // ---- 考试年度 ----
  YEAR_VIEW: 'exam:year:view',
  YEAR_ADD: 'exam:year:add',
  YEAR_UPDATE: 'exam:year:update',
  YEAR_DELETE: 'exam:year:delete',

  // ---- 年度科目 ----
  YEAR_SUBJECT_VIEW: 'exam:year-subject:view',
  YEAR_SUBJECT_ADD: 'exam:year-subject:add',
  YEAR_SUBJECT_UPDATE: 'exam:year-subject:update',
  YEAR_SUBJECT_DELETE: 'exam:year-subject:delete',

  // ---- 专业方向 ----
  SPECIALTY_VIEW: 'exam:specialty:view',
  SPECIALTY_ADD: 'exam:specialty:add',
  SPECIALTY_UPDATE: 'exam:specialty:update',
  SPECIALTY_DELETE: 'exam:specialty:delete',

  // ---- 系统管理：用户 ----
  SYS_USER_VIEW: 'system:user:view',
  SYS_USER_ADD: 'system:user:add',
  SYS_USER_UPDATE: 'system:user:update',
  SYS_USER_DELETE: 'system:user:delete',

  // ---- 系统管理：角色 ----
  SYS_ROLE_VIEW: 'system:role:view',
  SYS_ROLE_ADD: 'system:role:add',
  SYS_ROLE_UPDATE: 'system:role:update',
  SYS_ROLE_DELETE: 'system:role:delete',

  // ---- 系统管理：权限（只读，权限码随代码发布变更）----
  SYS_PERMISSION_VIEW: 'system:permission:view',

  // ---- 系统管理：操作日志（只读，审计数据不可改不可删）----
  SYS_OPERATION_LOG_VIEW: 'system:operation-log:view',

  // ---- 教学体系：讲师（只有增改查，没有删除）----
  // 讲师下线通过 status = DISABLED 实现，见 TeacherListView 的下线按钮
  TEACHER_VIEW: 'teaching:teacher:view',
  TEACHER_ADD: 'teaching:teacher:add',
  TEACHER_UPDATE: 'teaching:teacher:update',
} as const

/** 所有权限码的联合类型 */
export type PermissionCode = (typeof PERMISSIONS)[keyof typeof PERMISSIONS]
