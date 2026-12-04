import { request } from './request'

/**
 * 考试项目相关接口。
 *
 * <h3>字段类型必须与后端 VO 严格对齐</h3>
 * <table border="1">
 *   <caption>易错字段</caption>
 *   <tr><th>字段</th><th>TypeScript 类型</th><th>为什么不能写错</th></tr>
 *   <tr><td>{@code id}</td><td>{@code string}</td>
 *       <td>后端用 {@code @JsonLongToString} 把 19 位雪花ID 序列化成字符串。
 *       若这里写成 {@code number}，TS 编译不报错（运行时是字符串），
 *       但会写出 {@code item.id === 1} 这种永远为 false 的判断</td></tr>
 *   <tr><td>{@code mainYear}</td><td>{@code number | null}</td>
 *       <td>年份是数字，可能为空（未设置主推年度）</td></tr>
 *   <tr><td>{@code sort}</td><td>{@code number}</td><td>排序值参与比较，不能是字符串</td></tr>
 * </table>
 *
 * <h3>请求/响应都不需要手动解包</h3>
 * <p>{@code request.ts} 的响应拦截器已经判断了 {@code code === 200} 并取出 {@code data}，
 * 所以这里拿到的直接是业务数据，不要写 {@code res.data.data}。</p>
 */

/** 列表与详情返回的项目数据，对应后端 {@code ExamProjectAdminVO} */
export interface ExamProjectVO {
  /** 雪花ID，字符串形式 */
  id: string
  /** 项目名称，如「一级建造师」 */
  name: string
  /** 项目编码，业务唯一，可为空 */
  code: string | null
  /** 项目描述 */
  description: string | null
  /** 主推年度（展示语义），可为空 */
  mainYear: number | null
  /** 排序值，越小越靠前 */
  sort: number
  /** 展示状态：ENABLED / DISABLED */
  status: string
  /** 创建人ID，字符串形式 */
  createdBy: string | null
  /** 更新人ID，字符串形式 */
  updatedBy: string | null
  /** 创建时间，ISO-8601 字符串 */
  createdAt: string | null
  /** 更新时间，ISO-8601 字符串 */
  updatedAt: string | null
}

/** 新增与修改的请求体，对应后端 {@code ExamProjectSaveDTO} */
export interface ExamProjectSaveBody {
  /** 修改时携带；新增时忽略（后端会强制置空） */
  id?: string | null
  /** 项目名称，必填 */
  name: string
  /** 项目编码，可空 */
  code?: string | null
  /** 项目描述 */
  description?: string | null
  /** 主推年度 */
  mainYear?: number | null
  /** 排序值 */
  sort?: number | null
  /** 展示状态，必填 */
  status: string
}

/** 列表查询条件，对应后端 {@code ExamProjectQuery} */
export interface ExamProjectListQuery {
  /** 页码，从 1 开始 */
  pageNum?: number
  /** 每页条数，后端上限 100 */
  pageSize?: number
  /** 关键字，同时匹配名称与编码 */
  keyword?: string | null
  /** 状态筛选 */
  status?: string | null
  /** 主推年度筛选 */
  mainYear?: number | null
}

/**
 * 分页结果，对应后端 {@code PageResult}。
 *
 * <p>泛型化是因为其他模块也会有分页，可复用这个类型。</p>
 */
export interface PageData<T> {
  list: T[]
  total: number
  pageNum: number
  pageSize: number
}

/** 分页查询考试项目 */
export function fetchExamProjectPage(params: ExamProjectListQuery) {
  return request<PageData<ExamProjectVO>>({
    url: '/exam/projects',
    method: 'get',
    params,
  })
}

/** 查询考试项目详情 */
export function fetchExamProjectDetail(id: string) {
  return request<ExamProjectVO>({
    url: `/exam/projects/${id}`,
    method: 'get',
  })
}

/** 新建考试项目，返回新项目的ID */
export function createExamProject(body: ExamProjectSaveBody) {
  return request<string>({
    url: '/exam/projects',
    method: 'post',
    data: body,
  })
}

/** 修改考试项目。注意 id 在路径上，请求体里的 id 会被后端忽略 */
export function updateExamProject(id: string, body: ExamProjectSaveBody) {
  return request<void>({
    url: `/exam/projects/${id}`,
    method: 'put',
    data: body,
  })
}

/** 删除考试项目（后端为逻辑删除） */
export function deleteExamProject(id: string) {
  return request<void>({
    url: `/exam/projects/${id}`,
    method: 'delete',
  })
}
