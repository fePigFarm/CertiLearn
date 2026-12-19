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
  /** 创建人显示名：昵称优先，为空时用账号 */
  createdByName: string | null
  /** 更新人显示名：昵称优先，为空时用账号 */
  updatedByName: string | null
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
  /** 创建人显示名：昵称优先，为空时用账号 */
  createdByName: string | null
  /** 更新人显示名：昵称优先，为空时用账号 */
  updatedByName: string | null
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
  /** 创建人显示名：昵称优先，为空时用账号 */
  createdByName: string | null
  /** 更新人显示名：昵称优先，为空时用账号 */
  updatedByName: string | null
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

// =====================================================================
// 年度科目
// =====================================================================

/**
 * 年度科目列表与详情数据，对应后端 {@code ExamYearSubjectAdminVO}。
 *
 * <h3>这是一张「关联表」，但带自己的业务属性</h3>
 * <p>它把「哪一年」和「哪门课」连起来：{@code projectYearId} + {@code subjectId}。
 * 同时保存当年叫法（{@code nameSnapshot}）、排序、分类、说明、展示状态，
 * 所以它有独立主键和生命周期，不是纯粹的中间表。</p>
 *
 * <h3>为什么要同时展示 {@code nameSnapshot} 和 {@code subjectName}</h3>
 * <table border="1">
 *   <caption>两个名字含义不同，缺一不可</caption>
 *   <tr><th>字段</th><th>含义</th><th>被删/改名时</th></tr>
 *   <tr><td>{@code nameSnapshot}</td>
 *       <td>这个年度展示用的名字，可能是当年的旧叫法</td>
 *       <td><b>不变</b> —— 这正是快照存在的意义</td></tr>
 *   <tr><td>{@code subjectName}</td>
 *       <td>基础科目<b>当前</b>名称，让运营认出「这是哪门课」</td>
 *       <td>科目被逻辑删除时为 null</td></tr>
 * </table>
 *
 * <p>举个真实场景：科目今年改名成「建设工程经济（2026版）」，
 * 2024 年度的快照仍是「建设工程经济」。只看快照会以为有两门课，
 * 只看当前名又看不出历史差异 —— 所以列表里两个都要出现。</p>
 */
export interface ExamYearSubjectVO {
  /** 年度科目ID，字符串形式 */
  id: string
  /** 所属项目考试年度ID，字符串形式 */
  projectYearId: string
  /** 关联的基础科目ID，字符串形式 */
  subjectId: string
  /** 当年科目名称快照（列表主标题） */
  nameSnapshot: string
  /** 基础科目当前名称；科目已删除时为 null */
  subjectName: string | null
  /** 所属项目ID，用于跳转，字符串形式 */
  projectId: string
  /** 所属项目名称；项目已删除时为 null */
  projectName: string | null
  /** 考试年度，如 2026 */
  examYear: number | null
  /**
   * 是否专业科目。{@code true} 专业科目、{@code false} 公共科目。
   *
   * <p>只有专业科目才会在下一层挂「专业方向」（原型 T06）。</p>
   */
  isSpecialty: boolean | null
  /** 分类的中文标签「专业科目 / 公共科目」，由后端算好，直接展示 */
  specialtyLabel: string | null
  /** 排序值，越小越靠前 */
  sort: number
  /** 本年度科目说明 */
  description: string | null
  /** 展示状态码：ENABLED / DISABLED */
  status: string
  /** 创建人ID */
  createdBy: string | null
  /** 更新人ID */
  updatedBy: string | null
  /** 创建人显示名：昵称优先，为空时用账号 */
  createdByName: string | null
  /** 更新人显示名：昵称优先，为空时用账号 */
  updatedByName: string | null
  /** 创建时间 */
  createdAt: string | null
  /** 更新时间 */
  updatedAt: string | null
}

/**
 * 年度科目新增 / 修改的请求体，对应后端 {@code ExamYearSubjectSaveDTO}。
 *
 * <h3>表单里没有「项目」字段</h3>
 * <p>年度属于某项目，科目也属于某项目，选定这两个 ID 之后项目是<b>推导</b>出来的。
 * 独立填一个项目字段就会造出「选了项目 A，却挑了项目 B 的科目」这种三方矛盾。</p>
 *
 * <p>后端会校验两者必须同项目，不一致返回 409
 * （{@code 年度和考试科目须属于同一项目}）。</p>
 *
 * <h3>{@code nameSnapshot} 必须由调用方给，后端不会自动取科目名</h3>
 * <p>因为运营可能想让 2026 年显示「建设工程经济（2026版）」这类修饰。
 * 后端自动复制 {@code subject.name} 就等于剥夺了「当年单独命名」的能力。</p>
 */
export interface ExamYearSubjectSaveBody {
  /** 兼容字段；新增与修改都被后端忽略 */
  id?: string | null
  /** 所属项目考试年度ID，必填 */
  projectYearId: string
  /** 关联的基础科目ID，必填 */
  subjectId: string
  /** 当年科目名称快照，必填，通常预填科目当前名 */
  nameSnapshot: string
  /** 排序值，越小越靠前 */
  sort?: number | null
  /** 科目分类，必填：true 专业科目 / false 公共科目 */
  isSpecialty: boolean
  /** 本年度科目说明，可清空 */
  description?: string | null
  /** 展示状态，必填 */
  status: string
}

/**
 * 年度科目列表查询条件，对应后端 {@code ExamYearSubjectQuery}。
 *
 * <h3>{@code isSpecialty} 不能用 boolean</h3>
 * <p>它要表达三种状态：{@code true} 只要专业科目、{@code false} 只要<b>公共</b>科目、
 * {@code undefined} 不限。</p>
 *
 * <p>所以<b>千万不能</b>写 {@code isSpecialty: query.isSpecialty || undefined} ——
 * 那会把 {@code false}（要公共科目）误当成「不筛选」，筛选框选了「公共科目」
 * 却返回全部数据。构造参数时必须显式判断 {@code !== null}。</p>
 *
 * <h3>{@code keyword} 搜的是快照名称</h3>
 * <p>不是科目主表的当前名称。这样才符合语义：搜历史年度的旧名字能搜到，
 * 因为那些年度当年确实叫那个名字。代价是科目改名后用新名字搜不到历史年度。</p>
 */
export interface ExamYearSubjectListQuery {
  /** 页码，从 1 开始 */
  pageNum?: number
  /** 每页条数，后端上限 100 */
  pageSize?: number
  /** 按所属年度筛选（下钻用），为空表示不限 */
  projectYearId?: string | null
  /** 按基础科目筛选（反向查询「这门课被哪些年度开过」） */
  subjectId?: string | null
  /** 关键字，模糊匹配当年名称快照 */
  keyword?: string | null
  /** 分类筛选：true 专业科目 / false 公共科目 / undefined 不限 */
  isSpecialty?: boolean
  /** 展示状态筛选 */
  status?: string | null
}

/** 分页查询年度科目（跨年度平铺） */
export function fetchExamYearSubjectPage(params: ExamYearSubjectListQuery) {
  return request<PageData<ExamYearSubjectVO>>({
    url: '/exam/year-subjects',
    method: 'get',
    params,
  })
}

/** 查询年度科目详情 */
export function fetchExamYearSubjectDetail(id: string) {
  return request<ExamYearSubjectVO>({
    url: `/exam/year-subjects/${id}`,
    method: 'get',
  })
}

/** 把科目添加到年度，返回新记录的字符串ID */
export function createExamYearSubject(body: ExamYearSubjectSaveBody) {
  return request<string>({
    url: '/exam/year-subjects',
    method: 'post',
    data: body,
  })
}

/** 修改年度科目。注意 id 在路径上，请求体里的 id 会被后端忽略 */
export function updateExamYearSubject(id: string, body: ExamYearSubjectSaveBody) {
  return request<void>({
    url: `/exam/year-subjects/${id}`,
    method: 'put',
    data: body,
  })
}

/** 从年度移除科目（逻辑删除；已被专业方向引用时会被拒绝） */
export function deleteExamYearSubject(id: string) {
  return request<void>({
    url: `/exam/year-subjects/${id}`,
    method: 'delete',
  })
}

// =====================================================================
// 专业方向
// =====================================================================

/**
 * 专业方向列表与详情数据，对应后端 {@code ExamSpecialtyAdminVO}。
 *
 * <h3>它是业务链的叶子节点</h3>
 * <pre>
 * 项目 → 年度 → 年度科目（必须是专业科目）→ 专业方向（本接口）
 * </pre>
 *
 * <p>课程版本关联的是「年度科目」而不是专业，所以没有下游表引用专业。
 * 这带来两个实际差异：</p>
 * <ul>
 *   <li><b>删除不需要引用保护</b> —— 前面三个模块删除前都要检查「有没有被引用」，
 *       这里没有，删除后也能重新添加同编码的专业</li>
 *   <li><b>只能挂在专业科目下</b> —— 公共科目（建设工程经济、法规）不存在
 *       「选哪个方向」的问题，挂上去会产生「建设工程经济 · 建筑工程」这种荒谬组合</li>
 * </ul>
 *
 * <h3>为什么要返回三层父级信息</h3>
 * <p>「建筑工程」这个名字在多个项目、多个科目下都会出现。只给科目名的话，
 * 运营看到两个「建筑工程」分不清是一建的还是二建的。所以 VO 把
 * 「项目 · 年度 · 科目」三层上下文都带上：</p>
 * <pre>
 * 建筑工程
 * 一级建造师 · 2026 · 专业工程管理与实务
 * </pre>
 */
export interface ExamSpecialtyVO {
  /** 专业ID，字符串形式 */
  id: string
  /** 所属年度科目ID，字符串形式 */
  yearSubjectId: string
  /** 专业名称，如「建筑工程」 */
  name: string
  /** 专业编码，同一科目内唯一，可为空 */
  code: string | null
  /** 所属年度科目的名称快照 */
  yearSubjectName: string | null
  /**
   * 父级年度科目是否为专业科目。
   *
   * <p>正常应为 {@code true}。为 {@code false} 说明是脏数据（历史数据或直接改库产生），
   * 页面应显式标出来，便于运营发现并清理 —— 隐藏问题不如暴露问题。</p>
   */
  yearSubjectIsSpecialty: boolean | null
  /** 所属项目ID，字符串形式 */
  projectId: string | null
  /** 所属项目名称；项目已删除时为 null */
  projectName: string | null
  /** 考试年度，如 2026 */
  examYear: number | null
  /** 展示状态码：ENABLED / DISABLED */
  status: string
  /** 创建人ID */
  createdBy: string | null
  /** 更新人ID */
  updatedBy: string | null
  /** 创建人显示名：昵称优先，为空时用账号 */
  createdByName: string | null
  /** 更新人显示名：昵称优先，为空时用账号 */
  updatedByName: string | null
  /** 创建时间 */
  createdAt: string | null
  /** 更新时间 */
  updatedAt: string | null
}

/**
 * 专业方向新增 / 修改的请求体，对应后端 {@code ExamSpecialtySaveDTO}。
 *
 * <h3>为什么没有 description</h3>
 * <p>表里就没有这个字段，原型 T06 的字段列表也只有「专业名称、编码、
 * 年度科目、展示状态」四项。</p>
 *
 * <p>原型里的「引用说明」是<b>只读展示</b>（说明该专业被哪些课程版本使用），
 * 不是可编辑字段，所以不该出现在提交体里。</p>
 *
 * <h3>{@code yearSubjectId} 必须指向专业科目</h3>
 * <p>后端会校验，不是专业科目返回 409。前端下拉虽会过滤候选，
 * 但那只是「方便」，不能当校验用 —— 直接调接口就能绕过。</p>
 */
export interface ExamSpecialtySaveBody {
  /** 兼容字段；新增与修改都被后端忽略 */
  id?: string | null
  /** 所属年度科目ID，必填，且必须是专业科目 */
  yearSubjectId: string
  /** 专业名称，必填 */
  name: string
  /** 专业编码，可空。后端会 trim；同科目内唯一 */
  code?: string | null
  /** 展示状态，必填 */
  status: string
}

/**
 * 专业方向列表查询条件，对应后端 {@code ExamSpecialtyQuery}。
 *
 * <h3>{@code keyword} 同时搜专业名与编码</h3>
 * <p>两者都在本表，所以筛选不需要 JOIN —— JOIN 只用在了「显示父级信息」上。</p>
 *
 * <p>注意它<b>不搜父级科目名</b>。想按科目范围查请用 {@code yearSubjectId}，
 * 把科目名打进关键字是搜不到的。</p>
 */
export interface ExamSpecialtyListQuery {
  /** 页码，从 1 开始 */
  pageNum?: number
  /** 每页条数，后端上限 100 */
  pageSize?: number
  /** 按所属年度科目筛选（下钻用），为空表示不限 */
  yearSubjectId?: string | null
  /** 关键字，模糊匹配专业名称与编码 */
  keyword?: string | null
  /** 展示状态筛选 */
  status?: string | null
}

/** 分页查询专业方向（跨科目平铺） */
export function fetchExamSpecialtyPage(params: ExamSpecialtyListQuery) {
  return request<PageData<ExamSpecialtyVO>>({
    url: '/exam/specialties',
    method: 'get',
    params,
  })
}

/** 查询专业方向详情 */
export function fetchExamSpecialtyDetail(id: string) {
  return request<ExamSpecialtyVO>({
    url: `/exam/specialties/${id}`,
    method: 'get',
  })
}

/** 新增专业方向，返回新记录的字符串ID */
export function createExamSpecialty(body: ExamSpecialtySaveBody) {
  return request<string>({
    url: '/exam/specialties',
    method: 'post',
    data: body,
  })
}

/** 修改专业方向。注意 id 在路径上，请求体里的 id 会被后端忽略 */
export function updateExamSpecialty(id: string, body: ExamSpecialtySaveBody) {
  return request<void>({
    url: `/exam/specialties/${id}`,
    method: 'put',
    data: body,
  })
}

/** 删除专业方向（逻辑删除；无下游引用，不会被业务规则拒绝） */
export function deleteExamSpecialty(id: string) {
  return request<void>({
    url: `/exam/specialties/${id}`,
    method: 'delete',
  })
}
