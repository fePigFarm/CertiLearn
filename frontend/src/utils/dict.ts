/**
 * 项目展示状态字典。
 *
 * <h3>为什么要有这一层，而不在页面里直接写字符串</h3>
 * <p>后端 {@code status} 用的是 {@code varchar} 存 {@code ENABLED} / {@code DISABLED}。
 * 如果页面里直接写 {@code status === 'ENABLED'}，一旦后端改枚举值（哪怕大小写变化），
 * 就要全项目搜索替换，而且**不会有任何编译报错**。集中定义后只需改一处。</p>
 *
 * <h3>为什么不用后端返回的字典接口</h3>
 * <p>当前枚举值少且稳定（只有两个），硬编码可接受。等字典项超过 10 个、
 * 或需要运营在后台维护时，再改成接口下发。</p>
 */

/**
 * 状态值字面量类型，用 as const 保证类型收窄
 *
 * <h3>为什么同时存在 DISPLAY_STATUS 和 PROJECT_STATUS</h3>
 * <p>后端 {@code DisplayStatus} 枚举被两个字段共用：</p>
 * <ul>
 *   <li>{@code exam_project.status}（项目的展示状态）</li>
 *   <li>{@code exam_project_year.display_status}（年度的展示状态）</li>
 * </ul>
 *
 * <p>所以前端不该叫「项目状态」，而应叫「展示状态」。{@code PROJECT_STATUS}
 * 是早期只有项目页时的命名，保留为别名以免改动已有页面；
 * <b>新代码请用 {@code DISPLAY_STATUS}</b>。</p>
 */
export const DISPLAY_STATUS = {
  ENABLED: 'ENABLED',
  DISABLED: 'DISABLED',
} as const

/** 展示状态值联合类型：'ENABLED' | 'DISABLED' */
export type DisplayStatus = (typeof DISPLAY_STATUS)[keyof typeof DISPLAY_STATUS]

/** @deprecated 改用 {@link DISPLAY_STATUS}，两者取值完全相同 */
export const PROJECT_STATUS = DISPLAY_STATUS

/** @deprecated 改用 {@link DisplayStatus} */
export type ProjectStatus = DisplayStatus

/** 展示状态对应的中文标签，用于表格展示 */
export const DISPLAY_STATUS_LABEL: Record<string, string> = {
  [DISPLAY_STATUS.ENABLED]: '启用',
  [DISPLAY_STATUS.DISABLED]: '停用',
}

/** @deprecated 改用 {@link DISPLAY_STATUS_LABEL} */
export const PROJECT_STATUS_LABEL = DISPLAY_STATUS_LABEL

/** 展示状态筛选下拉框与表单单选的选项 */
export const DISPLAY_STATUS_OPTIONS = [
  { label: '启用', value: DISPLAY_STATUS.ENABLED },
  { label: '停用', value: DISPLAY_STATUS.DISABLED },
]

/** @deprecated 改用 {@link DISPLAY_STATUS_OPTIONS} */
export const PROJECT_STATUS_OPTIONS = DISPLAY_STATUS_OPTIONS

/**
 * 取展示状态标签。
 *
 * <p>后端可能返回字典外的值（例如将来新增了状态但前端没更新），
 * 此时原样显示，避免表格出现空白让运营误以为数据丢失。</p>
 */
export function displayStatusLabel(status: string | null | undefined): string {
  if (!status) return '-'
  return DISPLAY_STATUS_LABEL[status] ?? status
}

/** @deprecated 改用 {@link displayStatusLabel} */
export const projectStatusLabel = displayStatusLabel

/**
 * 展示状态的 el-tag 类型，决定标签颜色。
 *
 * <p>Element Plus 的 tag type 只接受固定几个值，这里做一次映射，
 * 让页面不用关心颜色细节。</p>
 */
export function displayStatusTagType(status: string | null | undefined): 'success' | 'info' {
  return status === DISPLAY_STATUS.ENABLED ? 'success' : 'info'
}

/** @deprecated 改用 {@link displayStatusTagType} */
export const projectStatusTagType = displayStatusTagType

// =====================================================================
// 报名状态（年度）
// =====================================================================

/**
 * 报名状态字典，与后端 {@code EnrollmentStatus} 对应。
 *
 * <h3>为什么这里需要完整映射，而展示状态只用 label 函数</h3>
 * <p>年度列表的「报名状态」有<b>三种</b>取值，且表单里要用下拉框选择，
 * 所以需要「值 + 标签 + 下拉选项」三样东西。</p>
 *
 * <p>注意：后端 VO 已经返回 {@code enrollmentStatusLabel}，
 * 列表展示<b>应优先用它</b>，这样后端改文案时前端不用跟着改。
 * 这里的映射主要用于两处：</p>
 * <ul>
 *   <li>表单下拉框的选项（需要「选项列表」，后端没提供）</li>
 *   <li>后端返回未知值时的兜底展示</li>
 * </ul>
 */
export const ENROLLMENT_STATUS = {
  NOT_STARTED: 'NOT_STARTED',
  IN_PROGRESS: 'IN_PROGRESS',
  FINISHED: 'FINISHED',
} as const

/** 报名状态值联合类型 */
export type EnrollmentStatus = (typeof ENROLLMENT_STATUS)[keyof typeof ENROLLMENT_STATUS]

/** 报名状态对应的中文标签 */
export const ENROLLMENT_STATUS_LABEL: Record<string, string> = {
  [ENROLLMENT_STATUS.NOT_STARTED]: '未开始',
  [ENROLLMENT_STATUS.IN_PROGRESS]: '进行中',
  [ENROLLMENT_STATUS.FINISHED]: '已结束',
}

/** 报名状态筛选与表单下拉的选项 */
export const ENROLLMENT_STATUS_OPTIONS = [
  { label: '未开始', value: ENROLLMENT_STATUS.NOT_STARTED },
  { label: '进行中', value: ENROLLMENT_STATUS.IN_PROGRESS },
  { label: '已结束', value: ENROLLMENT_STATUS.FINISHED },
]

/**
 * 取报名状态标签。
 *
 * @param status 状态码
 * @param serverLabel 后端已翻译好的标签；有值时优先使用
 */
export function enrollmentStatusLabel(
  status: string | null | undefined,
  serverLabel?: string | null,
): string {
  if (serverLabel) return serverLabel
  if (!status) return '-'
  return ENROLLMENT_STATUS_LABEL[status] ?? status
}

/**
 * 报名状态的 el-tag 颜色。
 *
 * <p>语义映射：进行中要显眼（success），未开始是中性（info），
 * 已结束用默认灰色，避免列表一片彩色。</p>
 */
export function enrollmentStatusTagType(
  status: string | null | undefined,
): 'success' | 'warning' | 'info' {
  if (status === ENROLLMENT_STATUS.IN_PROGRESS) return 'success'
  if (status === ENROLLMENT_STATUS.NOT_STARTED) return 'warning'
  return 'info'
}

// =====================================================================
// 科目分类（年度科目）
// =====================================================================

/**
 * 科目分类字典，对应后端的 {@code is_specialty} 列。
 *
 * <h3>为什么这里的「值」是布尔，而其他字典是字符串</h3>
 * <p>数据库这一列是 {@code tinyint(1)}，MyBatis 映射成 {@code Boolean}。
 * 所以值就是 {@code true} / {@code false}，不是 {@code 'SPECIALTY'} 这类枚举码。</p>
 *
 * <p>这个差异会带来一个真实的坑：筛选条件里 {@code false} 是<b>有效值</b>
 * （只要公共科目），不能用 {@code isSpecialty || undefined} 这种方式清理空值 ——
 * 那会把 {@code false} 当成"没填"而丢掉条件，导致选「公共科目」却返回全部。</p>
 *
 * <h3>为什么列表展示不用这里的映射</h3>
 * <p>后端 VO 已经返回 {@code specialtyLabel}（「专业科目 / 公共科目」），
 * 列表直接用它 —— 文案要改时只改后端一处。这里的映射服务于两件事：</p>
 * <ul>
 *   <li>筛选下拉框的选项（后端没有提供选项列表接口）</li>
 *   <li>后端没给 label 时的兜底</li>
 * </ul>
 */
export const SUBJECT_CATEGORY = {
  /** 专业科目：还要在下一层挂专业方向 */
  SPECIALTY: true,
  /** 公共科目：所有专业都要考的那几门 */
  PUBLIC: false,
} as const

/** 科目分类值联合类型：true | false */
export type SubjectCategory = (typeof SUBJECT_CATEGORY)[keyof typeof SUBJECT_CATEGORY]

/** 科目分类对应的中文标签 */
export const SUBJECT_CATEGORY_LABEL: Record<string, string> = {
  true: '专业科目',
  false: '公共科目',
}

/**
 * 科目分类的筛选与表单选项。
 *
 * <p>顺序上「专业科目」在前：它是运营更常维护的那一类
 * （公共课通常一个项目只有两三门，专业课会随专业方向增多）。</p>
 */
export const SUBJECT_CATEGORY_OPTIONS = [
  { label: '专业科目', value: SUBJECT_CATEGORY.SPECIALTY },
  { label: '公共科目', value: SUBJECT_CATEGORY.PUBLIC },
]

/**
 * 取科目分类标签。
 *
 * @param isSpecialty 分类值；后端 VO 的 {@code isSpecialty}
 * @param serverLabel 后端已翻译好的标签；有值时优先使用
 */
export function subjectCategoryLabel(
  isSpecialty: boolean | null | undefined,
  serverLabel?: string | null,
): string {
  if (serverLabel) return serverLabel
  if (isSpecialty === null || isSpecialty === undefined) return '-'
  return SUBJECT_CATEGORY_LABEL[String(isSpecialty)] ?? '-'
}

/**
 * 科目分类的 el-tag 颜色。
 *
 * <p>专业科目用 warning（需要关注：它下面还要配专业方向，
 * 没配就是配置不完整），公共科目用 info（中性，不需要额外配置）。
 * 这个配色表达的是「还有下游待配置」，不是「哪个更重要」。</p>
 */
export function subjectCategoryTagType(
  isSpecialty: boolean | null | undefined,
): 'warning' | 'info' {
  return isSpecialty === true ? 'warning' : 'info'
}
