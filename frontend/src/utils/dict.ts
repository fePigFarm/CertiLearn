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

/** 状态值字面量类型，用 as const 保证类型收窄 */
export const PROJECT_STATUS = {
  ENABLED: 'ENABLED',
  DISABLED: 'DISABLED',
} as const

/** 状态值联合类型：'ENABLED' | 'DISABLED' */
export type ProjectStatus = (typeof PROJECT_STATUS)[keyof typeof PROJECT_STATUS]

/** 状态对应的中文标签，用于表格展示 */
export const PROJECT_STATUS_LABEL: Record<string, string> = {
  [PROJECT_STATUS.ENABLED]: '启用',
  [PROJECT_STATUS.DISABLED]: '停用',
}

/** 状态筛选下拉框的选项，直接喂给 el-select */
export const PROJECT_STATUS_OPTIONS = [
  { label: '启用', value: PROJECT_STATUS.ENABLED },
  { label: '停用', value: PROJECT_STATUS.DISABLED },
]

/**
 * 取状态标签。
 *
 * <p>后端可能返回字典外的值（例如将来新增了状态但前端没更新），
 * 此时原样显示，避免表格出现空白让运营误以为数据丢失。</p>
 */
export function projectStatusLabel(status: string | null | undefined): string {
  if (!status) return '-'
  return PROJECT_STATUS_LABEL[status] ?? status
}

/**
 * el-tag 的 type，决定标签颜色。
 *
 * <p>Element Plus 的 tag type 只接受固定几个值，这里做一次映射，
 * 让页面不用关心颜色细节。</p>
 */
export function projectStatusTagType(status: string | null | undefined): 'success' | 'info' {
  return status === PROJECT_STATUS.ENABLED ? 'success' : 'info'
}
