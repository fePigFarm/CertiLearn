/**
 * 教学体系的数据结构。
 *
 * <h3>字段必须与后端 VO 严格对齐</h3>
 * <p>所有 ID 字段都是 {@code string}：后端用 {@code @JsonLongToString} 把雪花 ID
 * 序列化成字符串。写成 {@code number} 会导致 {@code id === 1} 永远为 false。</p>
 *
 * <p>来源：{@code TeachingTeacherAdminVO}。</p>
 */

/** 讲师列表 / 详情 */
export interface TeachingTeacherAdminVO {
  /** 雪花ID，字符串形式 */
  id: string
  /** 讲师姓名 */
  name: string
  /** INTERNAL-自营 / EXTERNAL-外部合作 */
  cooperationType: string
  /** 讲师简介 */
  introduction: string | null
  /** 擅长领域 */
  expertise: string | null
  /** ENABLED / DISABLED */
  status: string
  /**
   * 引用该讲师的课程数量。
   *
   * <p>用于删除前判断影响范围。0 表示可以安全删除。</p>
   */
  courseCount: number
  /** 创建人ID */
  createdBy: string | null
  /** 创建人显示名 */
  createdByName: string | null
  /** 更新人ID */
  updatedBy: string | null
  /** 更新人显示名 */
  updatedByName: string | null
  createdAt: string | null
  updatedAt: string | null
}

/** 讲师新增 / 修改请求 */
export interface TeachingTeacherSaveDTO {
  /** 修改时必传，新增时不传 */
  id?: string
  name: string
  /** INTERNAL / EXTERNAL */
  cooperationType: string
  introduction?: string
  expertise?: string
  /** ENABLED / DISABLED */
  status: string
}
