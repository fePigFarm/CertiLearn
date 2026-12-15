/**
 * 年份输入的公共约定。
 *
 * <h3>为什么需要这一层</h3>
 * <p>Element Plus 的 {@code el-date-picker type="year"} 让运营只能从年面板选年份，
 * 比 {@code el-input-number} 手打更不容易出错（不会出现 20261、20 这类脏值）。</p>
 *
 * <p>但它的 {@code v-model} 是 <b>Date 对象</b>，而后端字段是 {@code Integer}：
 * 前端提交前必须转回数字，后端返回数字后又要转成 Date 才能回填。
 * 这个转换散落在四个组件里迟早会写歪（比如有人用 {@code toISOString().slice(0,4)}，
 * 在负时区会得到上一年），所以集中在这里，各页面只调函数。</p>
 *
 * <h3>为什么用 Date 而不是 value-format="YYYY" 直接存字符串</h3>
 * <p>两种做法都能跑通。用 Date 的理由是 {@code disabled-date} 回调本来就接收 Date，
 * 判定边界时不需要再解析字符串；代价是提交前要转一次数字。
 * 反过来用字符串的话，转换点变成「每次比较和提交都要 Number()」，且类型从
 * {@code number} 悄悄变成 {@code string}，更容易在 {@code === 2026} 这类判断上出错。</p>
 *
 * <h3>边界为什么是 2000 ~ 2100</h3>
 * <p>与后端三处校验保持一致，改边界时两边要同步：</p>
 * <ul>
 *   <li>{@code ExamProjectYearSaveDTO#examYear}（@Min/@Max）</li>
 *   <li>{@code ExamProjectYearQuery#examYear}（@Min/@Max）</li>
 *   <li>{@code ExamProjectSaveDTO#mainYear}（@Min/@Max）</li>
 * </ul>
 */

/** 可选的起始年份。含 */
export const YEAR_MIN = 2000

/** 可选的结束年份。含 */
export const YEAR_MAX = 2100

/** 年份是否落在允许区间内 */
export function isYearInRange(year: number): boolean {
  return year >= YEAR_MIN && year <= YEAR_MAX
}

/**
 * 数字年份 → Date，供 {@code el-date-picker} 回填。
 *
 * <p>用 {@code new Date(year, 0, 1)}（本地时区 1 月 1 日）而不是
 * {@code new Date(`${year}-01-01`) }：
 * 后者在 UTC+8 下解析结果一致，但在负时区会被当成 UTC 零点，
 * 取 {@code getFullYear()} 可能得到上一年。</p>
 *
 * @param year 后端返回的数字年份；null / undefined 表示未设置
 * @returns 年份面板可识别的 Date；未设置时返回 null（清空状态）
 */
export function yearToDate(year: number | null | undefined): Date | null {
  if (year === null || year === undefined) return null
  return new Date(year, 0, 1)
}

/**
 * Date → 数字年份，提交给后端。
 *
 * @param date 年份面板的当前值
 * @returns 数字年份；未选择时返回 null
 */
export function dateToYear(date: Date | null | undefined): number | null {
  if (!date) return null
  return date.getFullYear()
}

/**
 * {@code el-date-picker} 的 {@code disabled-date} 回调。
 *
 * <p>年份面板会对「该年的每一天」逐一调用这个函数，
 * 只有<b>整年全部返回 true</b> 时该年份才会被整体置灰
 * （见 Element Plus 的 {@code basic-year-table}）。
 * 因此这里按 {@code getFullYear()} 判断即可，不必关心月日。</p>
 *
 * <p>注意它<b>只拦面板点击</b>。运营手动输入 1999 时仍能触发解析，
 * 所以表单里还要配一条 validator 兜底，两者缺一不可。</p>
 */
export function isDisabledYear(date: Date): boolean {
  return !isYearInRange(date.getFullYear())
}
