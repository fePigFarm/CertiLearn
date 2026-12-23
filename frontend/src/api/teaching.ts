import { request } from './request'
import type { PageData, PageQuery } from '@/types/system'
import type { TeachingTeacherAdminVO, TeachingTeacherSaveDTO } from '@/types/teaching'

/**
 * 教学体系接口：讲师。
 *
 * <h3>为什么分页类型复用 {@code PageData}</h3>
 * <p>后端的 {@code PageResult} 结构对所有模块都一样（list / total / pageNum / pageSize），
 * 定义在 {@code types/system.ts} 里。复用比每个模块各写一份更好——
 * 结构变了只改一处。</p>
 */

// ============================================================================
// 讲师
// ============================================================================

/** 讲师列表查询参数 */
export interface TeachingTeacherQuery extends PageQuery {
  /** 关键字，匹配姓名或擅长领域 */
  keyword?: string
  /** INTERNAL / EXTERNAL */
  cooperationType?: string
  /** ENABLED / DISABLED */
  status?: string
}

/** 分页查询讲师列表 */
export function fetchTeacherPage(params: TeachingTeacherQuery) {
  return request<PageData<TeachingTeacherAdminVO>>({
    url: '/teaching/teachers',
    method: 'get',
    params,
  })
}

/** 查询讲师详情 */
export function fetchTeacherDetail(id: string) {
  return request<TeachingTeacherAdminVO>({
    url: `/teaching/teachers/${id}`,
    method: 'get',
  })
}

/**
 * 新增讲师。
 *
 * <p>返回字符串 ID：雪花 ID 是 19 位，超过 JS 安全整数范围。</p>
 */
export function createTeacher(data: TeachingTeacherSaveDTO) {
  return request<string>({
    url: '/teaching/teachers',
    method: 'post',
    data,
  })
}

/**
 * 修改讲师。以路径 id 为准，请求体里的 id 会被后端忽略。
 *
 * <p><b>本接口同时承担"上线 / 下线"</b>：把 {@code status} 改成
 * {@code DISABLED} 即为下线。不单独提供开关接口——下线只是改一个字段，
 * 和"改简介"没有本质区别。</p>
 */
export function updateTeacher(id: string, data: TeachingTeacherSaveDTO) {
  return request<void>({
    url: `/teaching/teachers/${id}`,
    method: 'put',
    data,
  })
}
