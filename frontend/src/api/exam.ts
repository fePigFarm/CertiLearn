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

// =====================================================================
// 考试年度
// =====================================================================

/**
 * 年度列表与详情数据，对应后端 {@code ExamProjectYearAdminVO}。
 *
 * <h3>三个需要留意的字段</h3>
 * <table border="1">
 *   <caption>易错点</caption>
 *   <tr><th>字段</th><th>类型</th><th>说明</th></tr>
 *   <tr><td>{@code id} / {@code projectId}</td><td>{@code string}</td>
 *       <td>雪花ID 由后端转成字符串。写成 {@code number} 编译不报错，
 *       但 {@code id === 1} 会永远为 false</td></tr>
 *   <tr><td>{@code projectName}</td><td>{@code string | null}</td>
 *       <td>项目被逻辑删除后为 null，页面需给兜底文案</td></tr>
 *   <tr><td>{@code enrollmentStatusLabel}</td><td>{@code string}</td>
 *       <td>后端已翻译好的中文，前端直接展示，不要再写一份映射</td></tr>
 * </table>
 */
export interface ExamProjectYearVO {
  /** 年度ID，字符串形式 */
  id: string
  /** 所属项目ID，字符串形式 */
  projectId: string
  /** 所属项目名称；项目已删除时为 null */
  projectName: string | null
  /** 所属项目编码，用于区分重名项目 */
  projectCode: string | null
  /** 考试年度，如 2026 */
  examYear: number
  /** 报名状态码：NOT_STARTED / IN_PROGRESS / FINISHED */
  enrollmentStatus: string
  /** 报名状态中文标签，如「进行中」 */
  enrollmentStatusLabel: string
  /** 展示状态码：ENABLED / DISABLED */
  displayStatus: string
  /** 是否为所属项目的主推年度 */
  isMainYear: boolean
  /** 年度说明 */
  description: string | null
  /** 创建人ID */
  createdBy: string | null
  /** 更新人ID */
  updatedBy: string | null
  /** 创建时间 */
  createdAt: string | null
  /** 更新时间 */
  updatedAt: string | null
}

/**
 * 年度新增 / 修改的请求体，对应后端 {@code ExamProjectYearSaveDTO}。
 *
 * <p>后端是「完整表单提交」语义：必填字段必须每次都给，
 * {@code description} 省略或传 null 都表示清空。所以不能用
 * 「只发改动的字段」那种 patch 写法。</p>
 */
export interface ExamProjectYearSaveBody {
  /** 兼容字段；新增与修改都被后端忽略 */
  id?: string | null
  /** 所属项目ID，必填 */
  projectId: string
  /** 考试年度，必填，2000～2100 */
  examYear: number
  /** 报名状态，必填 */
  enrollmentStatus: string
  /** 年度说明，可清空 */
  description?: string | null
  /** 展示状态，必填 */
  displayStatus: string
}

/** 年度列表查询条件，对应后端 {@code ExamProjectYearQuery} */
export interface ExamProjectYearListQuery {
  /** 页码，从 1 开始 */
  pageNum?: number
  /** 每页条数，后端上限 100 */
  pageSize?: number
  /** 按所属项目筛选，为空表示不限 */
  projectId?: string | null
  /** 关键字，匹配所属项目的名称或编码 */
  keyword?: string | null
  /** 按考试年度精确筛选 */
  examYear?: number | null
  /** 报名状态筛选 */
  enrollmentStatus?: string | null
  /** 展示状态筛选 */
  displayStatus?: string | null
}

/** 分页查询考试年度（跨项目平铺） */
export function fetchExamYearPage(params: ExamProjectYearListQuery) {
  return request<PageData<ExamProjectYearVO>>({
    url: '/exam/years',
    method: 'get',
    params,
  })
}

/** 查询考试年度详情 */
export function fetchExamYearDetail(id: string) {
  return request<ExamProjectYearVO>({
    url: `/exam/years/${id}`,
    method: 'get',
  })
}

/** 新建考试年度，返回新记录的字符串ID */
export function createExamYear(body: ExamProjectYearSaveBody) {
  return request<string>({
    url: '/exam/years',
    method: 'post',
    data: body,
  })
}

/** 修改考试年度。注意 id 在路径上，请求体里的 id 会被后端忽略 */
export function updateExamYear(id: string, body: ExamProjectYearSaveBody) {
  return request<void>({
    url: `/exam/years/${id}`,
    method: 'put',
    data: body,
  })
}

/** 删除考试年度（后端为逻辑删除；存在有效年度科目时会被拒绝） */
export function deleteExamYear(id: string) {
  return request<void>({
    url: `/exam/years/${id}`,
    method: 'delete',
  })
}

// =====================================================================
// 考试科目
// =====================================================================

/**
 * 科目列表与详情数据，对应后端 {@code ExamSubjectAdminVO}。
 *
 * <h3>为什么科目挂在项目下，却用平铺接口</h3>
 * <p>科目是长期档案（「建设工程经济」这门课不会因为换年就消失），
 * 它属于项目而不属于某个年度；年度与科目的关系由「年度科目」承载。
 * 后台原型 T04 是独立菜单页，表格里带「所属项目」列、支持跨项目搜索，
 * 所以路径是 {@code /exam/subjects}，{@code projectId} 只是筛选条件。</p>
 *
 * <h3>两个必须留意的字段</h3>
 * <table border="1">
 *   <caption>易错点</caption>
 *   <tr><th>字段</th><th>类型</th><th>说明</th></tr>
 *   <tr><td>{@code id} / {@code projectId}</td><td>{@code string}</td>
 *       <td>雪花ID 由后端 {@code @JsonLongToString} 序列化成字符串。
 *       写成 {@code number} 编译不报错，但 {@code id === 1} 永远为 false</td></tr>
 *   <tr><td>{@code status}</td><td>{@code string}</td>
 *       <td>科目表列名叫 {@code status}，年度表叫 {@code display_status}，
 *       VO 字段名也就不同。取值都是 ENABLED / DISABLED</td></tr>
 * </table>
 *
 * <p>{@code projectName} / {@code projectCode} 在所属项目被逻辑删除后为 null，
 * 页面必须给兜底文案，不能显示空白。</p>
 */
export interface ExamSubjectVO {
  /** 科目ID，字符串形式 */
  id: string
  /** 所属考试项目ID，字符串形式 */
  projectId: string
  /** 所属项目名称；项目已删除时为 null */
  projectName: string | null
  /** 所属项目编码，用于区分重名项目 */
  projectCode: string | null
  /** 科目名称，如「建设工程经济」 */
  name: string
  /** 科目编码，同项目内唯一，可为空 */
  code: string | null
  /** 科目描述 */
  description: string | null
  /** 展示状态码：ENABLED / DISABLED */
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

/**
 * 科目新增 / 修改的请求体，对应后端 {@code ExamSubjectSaveDTO}。
 *
 * <p>同样是「完整表单提交」语义：必填字段每次都要给，
 * {@code description} 省略或传 null 表示<b>清空</b>
 * （后端实体上是 {@code FieldStrategy.ALWAYS}，不会跳过 null 字段）。</p>
 *
 * <p>修改时 {@code projectId} 可以换，但科目一旦被年度科目引用，
 * 后端会返回 409 拒绝 —— 否则会出现「项目 A 的年度里挂着项目 B 的科目」。
 * 这条判断要查库，前端不做，交给后端拒绝并提示。</p>
 */
export interface ExamSubjectSaveBody {
  /** 兼容字段；新增与修改都被后端忽略 */
  id?: string | null
  /** 所属项目ID，必填 */
  projectId: string
  /** 科目名称，必填 */
  name: string
  /** 科目编码，可空 */
  code?: string | null
  /** 科目描述，可清空 */
  description?: string | null
  /** 展示状态，必填 */
  status: string
}

/**
 * 科目列表查询条件，对应后端 {@code ExamSubjectQuery}。
 *
 * <p>与年度查询的一个差别：{@code keyword} 搜的是<b>科目自己的名称与编码</b>，
 * 不搜项目名。所以筛选时想「找某个项目下的科目」要用 {@code projectId}，
 * 而不是把项目名打进关键字。</p>
 */
export interface ExamSubjectListQuery {
  /** 页码，从 1 开始 */
  pageNum?: number
  /** 每页条数，后端上限 100 */
  pageSize?: number
  /** 按所属项目筛选，为空表示不限 */
  projectId?: string | null
  /** 关键字，同时匹配科目名称与科目编码 */
  keyword?: string | null
  /** 展示状态筛选 */
  status?: string | null
}

/** 分页查询考试科目（跨项目平铺） */
export function fetchExamSubjectPage(params: ExamSubjectListQuery) {
  return request<PageData<ExamSubjectVO>>({
    url: '/exam/subjects',
    method: 'get',
    params,
  })
}

/** 查询考试科目详情 */
export function fetchExamSubjectDetail(id: string) {
  return request<ExamSubjectVO>({
    url: `/exam/subjects/${id}`,
    method: 'get',
  })
}

/** 新建考试科目，返回新记录的字符串ID */
export function createExamSubject(body: ExamSubjectSaveBody) {
  return request<string>({
    url: '/exam/subjects',
    method: 'post',
    data: body,
  })
}

/** 修改考试科目。注意 id 在路径上，请求体里的 id 会被后端忽略 */
export function updateExamSubject(id: string, body: ExamSubjectSaveBody) {
  return request<void>({
    url: `/exam/subjects/${id}`,
    method: 'put',
    data: body,
  })
}

/** 删除考试科目（后端为逻辑删除；被年度科目引用时会被拒绝） */
export function deleteExamSubject(id: string) {
  return request<void>({
    url: `/exam/subjects/${id}`,
    method: 'delete',
  })
}
