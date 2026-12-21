import { request } from './request'
import type {
  PageData,
  PageQuery,
  SysOperationLogVO,
  SysPermissionAdminVO,
  SysRoleAdminVO,
  SysRoleSaveDTO,
  SysUserAdminVO,
  SysUserSaveDTO,
} from '@/types/system'

/**
 * 系统管理接口：用户、角色、权限。
 *
 * <h3>当前后端状态</h3>
 * <p>后端 Controller 只有路由骨架，返回的是<b>硬编码的假数据</b>。
 * 但接口签名和返回结构是真实的——前端按这些类型开发，
 * 等后端补完实现时<b>不需要改动任何前端代码</b>。</p>
 *
 * <h3>为什么权限只有查询接口</h3>
 * <p>权限码（如 {@code exam:project:add}）是开发时写在代码里的：
 * {@code @PreAuthorize("hasAuthority('exam:project:add')")}。
 * 如果让运营在界面上改权限码，代码里的注解不会跟着变，
 * 结果是「数据库里有但代码不认」的失效状态。</p>
 *
 * <p>所以权限是随代码发布变更的只读数据，管理界面只用来查看和分配。</p>
 */

// ============================================================================
// 用户管理
// ============================================================================

/** 用户列表查询参数 */
export interface SysUserQuery extends PageQuery {
  /** 关键字，匹配账号或昵称 */
  keyword?: string
  /** ENABLED / DISABLED */
  status?: string
}

/** 分页查询用户列表 */
export function fetchSysUserPage(params: SysUserQuery) {
  return request<PageData<SysUserAdminVO>>({
    url: '/system/users',
    method: 'get',
    params,
  })
}

/** 查询用户详情 */
export function fetchSysUserDetail(id: string) {
  return request<SysUserAdminVO>({
    url: `/system/users/${id}`,
    method: 'get',
  })
}

/**
 * 新建用户。
 *
 * <p>{@code password} 必填——后端需要 {@code encode} 后入库。</p>
 */
export function createSysUser(data: SysUserSaveDTO) {
  return request<string>({
    url: '/system/users',
    method: 'post',
    data,
  })
}

/**
 * 修改用户。
 *
 * <p>{@code password} 留空表示不修改密码，后端保留原哈希。</p>
 */
export function updateSysUser(id: string, data: SysUserSaveDTO) {
  return request<void>({
    url: `/system/users/${id}`,
    method: 'put',
    data,
  })
}

/** 删除用户（逻辑删除） */
export function deleteSysUser(id: string) {
  return request<void>({
    url: `/system/users/${id}`,
    method: 'delete',
  })
}

/**
 * 给用户分配角色。
 *
 * <p>覆盖式更新：传什么就是什么。传空数组表示清空该用户的所有角色。</p>
 *
 * <p>后端会同时清理该用户的 Redis 会话——权限变了，旧会话里的权限码已失效。</p>
 */
export function assignUserRoles(id: string, roleIds: string[]) {
  return request<void>({
    url: `/system/users/${id}/roles`,
    method: 'put',
    data: { roleIds },
  })
}

// ============================================================================
// 角色管理
// ============================================================================

/** 角色列表查询参数 */
export interface SysRoleQuery extends PageQuery {
  /** 关键字，匹配角色名称或编码 */
  keyword?: string
  /** ENABLED / DISABLED */
  status?: string
}

/** 分页查询角色列表 */
export function fetchSysRolePage(params: SysRoleQuery) {
  return request<PageData<SysRoleAdminVO>>({
    url: '/system/roles',
    method: 'get',
    params,
  })
}

/**
 * 查询全部启用角色（不分页）。
 *
 * <p>用于用户管理页的角色多选框。角色数量通常不多，一次拉全量更简单。</p>
 */
export function fetchAllSysRoles() {
  return request<SysRoleAdminVO[]>({
    url: '/system/roles/all',
    method: 'get',
  })
}

/** 查询角色详情 */
export function fetchSysRoleDetail(id: string) {
  return request<SysRoleAdminVO>({
    url: `/system/roles/${id}`,
    method: 'get',
  })
}

/** 新建角色 */
export function createSysRole(data: SysRoleSaveDTO) {
  return request<string>({
    url: '/system/roles',
    method: 'post',
    data,
  })
}

/** 修改角色。权限有变化时后端会清理相关用户的会话 */
export function updateSysRole(id: string, data: SysRoleSaveDTO) {
  return request<void>({
    url: `/system/roles/${id}`,
    method: 'put',
    data,
  })
}

/** 删除角色。角色下有用户时后端会拒绝（409） */
export function deleteSysRole(id: string) {
  return request<void>({
    url: `/system/roles/${id}`,
    method: 'delete',
  })
}

/**
 * 给角色分配权限。
 *
 * <p>覆盖式更新。后端会同时清理该角色下所有用户的 Redis 会话，
 * 让他们下次请求时重新登录以获取新权限。</p>
 */
export function assignRolePermissions(id: string, permissionIds: string[]) {
  return request<void>({
    url: `/system/roles/${id}/permissions`,
    method: 'put',
    data: { permissionIds },
  })
}

// ============================================================================
// 权限（只读）
// ============================================================================

/** 权限列表查询参数 */
export interface SysPermissionQuery extends PageQuery {
  /** 关键字，匹配权限名称或编码 */
  keyword?: string
  /** MENU / BUTTON / API */
  type?: string
}

/**
 * 分页查询权限列表。
 *
 * <p>默认 {@code pageSize} 给 200，因为权限数量不多（当前 29 个），
 * 分配界面通常需要一次拉全量。</p>
 */
export function fetchSysPermissionPage(params: SysPermissionQuery) {
  return request<PageData<SysPermissionAdminVO>>({
    url: '/system/permissions',
    method: 'get',
    params: { pageSize: 200, ...params },
  })
}

/** 查询权限详情 */
export function fetchSysPermissionDetail(id: string) {
  return request<SysPermissionAdminVO>({
    url: `/system/permissions/${id}`,
    method: 'get',
  })
}

// ============================================================================
// 操作日志（只读）
// ============================================================================

/**
 * 操作日志查询参数。
 *
 * <p><b>时间范围强烈建议传</b>：这张表随时间线性增长且永不删除，
 * 不带时间条件的分页会全表扫描。界面上默认填「最近 7 天」。</p>
 */
export interface SysOperationLogQuery extends PageQuery {
  /** 关键字，匹配操作描述或操作人账号 */
  keyword?: string
  /** 模块，如 exam / system */
  module?: string
  /** CREATE / UPDATE / DELETE / GRANT / LOGIN / LOGOUT / EXPORT */
  operationType?: string
  /** 操作人ID */
  userId?: string
  /** SUCCESS / FAIL */
  result?: string
  /** 对象类型，如 exam_project */
  targetType?: string
  /** 对象ID */
  targetId?: string
  /** 链路追踪ID，从日志文件拿到后反查 */
  traceId?: string
  /** 开始时间，格式 yyyy-MM-dd HH:mm:ss */
  startTime?: string
  /** 结束时间，格式 yyyy-MM-dd HH:mm:ss */
  endTime?: string
}

/**
 * 分页查询操作日志。
 *
 * <p>返回的列表<b>不含</b> {@code requestParams} 和 {@code userAgent}——
 * 这两个字段可能很长，列表页不需要。要看详情调 {@link fetchSysOperationLogDetail}。</p>
 */
export function fetchSysOperationLogPage(params: SysOperationLogQuery) {
  return request<PageData<SysOperationLogVO>>({
    url: '/system/operation-logs',
    method: 'get',
    params,
  })
}

/** 查询操作日志详情，比列表多返回请求参数和 UA */
export function fetchSysOperationLogDetail(id: string) {
  return request<SysOperationLogVO>({
    url: `/system/operation-logs/${id}`,
    method: 'get',
  })
}
