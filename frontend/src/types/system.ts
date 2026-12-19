/**
 * 系统管理（用户/角色/权限）的数据结构。
 *
 * <h3>字段必须与后端 VO 严格对齐</h3>
 * <p>所有 ID 字段都是 {@code string}：后端用 {@code @JsonLongToString} 把雪花 ID
 * 序列化成字符串。写成 {@code number} 会导致 {@code id === 1} 永远为 false。</p>
 *
 * <p>来源：{@code SysUserAdminVO}、{@code SysRoleAdminVO}、{@code SysPermissionAdminVO}。</p>
 */

/** 用户列表 / 详情 */
export interface SysUserAdminVO {
  /** 雪花ID，字符串形式 */
  id: string
  username: string
  nickname: string | null
  phone: string | null
  email: string | null
  /** ENABLED / DISABLED */
  status: string
  /** 最近登录时间，格式 yyyy-MM-dd HH:mm:ss */
  lastLoginAt: string | null
  createdAt: string | null
  /** 已分配的角色ID，用于回显多选框 */
  roleIds: string[]
  /** 已分配的角色名称，用于列表展示 */
  roleNames: string[]
  /** 创建人ID */
  createdBy: string | null
  /** 创建人显示名：昵称优先，为空时用账号 */
  createdByName: string | null
  /** 更新人ID */
  updatedBy: string | null
  /** 更新人显示名：昵称优先，为空时用账号 */
  updatedByName: string | null
}

/** 用户新增 / 修改请求 */
export interface SysUserSaveDTO {
  /** 修改时必传，新增时不传 */
  id?: string
  username: string
  /** 新增必填，修改时留空表示不改密码 */
  password?: string
  nickname?: string
  phone?: string
  email?: string
  status: string
  /** 覆盖式更新：传什么就是什么 */
  roleIds?: string[]
}

/** 角色列表 / 详情 */
export interface SysRoleAdminVO {
  id: string
  name: string
  code: string
  description: string | null
  status: string
  createdAt: string | null
  /** 已分配的权限ID，用于回显勾选状态 */
  permissionIds: string[]
  /** 使用该角色的用户数，用于删除前提示 */
  userCount: number
  /** 创建人ID */
  createdBy: string | null
  /** 创建人显示名：昵称优先，为空时用账号 */
  createdByName: string | null
  /** 更新人ID */
  updatedBy: string | null
  /** 更新人显示名：昵称优先，为空时用账号 */
  updatedByName: string | null
}

/** 角色新增 / 修改请求 */
export interface SysRoleSaveDTO {
  id?: string
  name: string
  /** 修改时不允许改 */
  code: string
  description?: string
  status: string
  /** 覆盖式更新 */
  permissionIds?: string[]
}

/** 权限列表 / 详情（只读） */
export interface SysPermissionAdminVO {
  id: string
  parentId: string | null
  name: string
  /** 权限码，如 exam:project:add */
  code: string
  /** MENU / BUTTON / API */
  type: string
  path: string | null
  sort: number
  status: string
  /** 被多少个角色使用 */
  roleCount: number
  /** 创建人ID */
  createdBy: string | null
  /** 创建人显示名：昵称优先，为空时用账号 */
  createdByName: string | null
  /** 更新人ID */
  updatedBy: string | null
  /** 更新人显示名：昵称优先，为空时用账号 */
  updatedByName: string | null
}

/** 分页查询的通用参数 */
export interface PageQuery {
  pageNum?: number
  pageSize?: number
}

/**
 * 分页结果，对应后端 {@code PageResult}。
 *
 * <p>放在 types 而不是某个 api 文件里：多个 api 模块都要用它，
 * 定义在其中一个 api 文件里会造成 api → api 的依赖，违反分层。</p>
 */
export interface PageData<T> {
  list: T[]
  total: number
  pageNum: number
  pageSize: number
}
