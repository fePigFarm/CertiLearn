/**
 * 学员端视图对象（C 端）。
 *
 * <p>服务于原型 specs 中的 S 系列页面（S01–S18）。<b>Web、微信小程序、App 共用这一套 VO</b>，
 * 因为三端调用的是同一组接口，差异只在交互层（深链、登录恢复、窄屏布局），不在数据结构层。</p>
 *
 * <h3>为什么现在只有 package-info，没有具体类</h3>
 * <p>V1.0 先完成管理端（{@code vo.admin}），学员端接口尚未建设。此处提前建包是为了：</p>
 * <ul>
 *   <li>在目录结构上固化"管理端 / 学员端分离"的边界，避免以后把学员端字段塞进管理端 VO</li>
 *   <li>让后来者（包括未来的自己）一眼看出这里将来放什么</li>
 * </ul>
 *
 * <h3>已知的形态差异（建类时的参考）</h3>
 *
 * <p><b>1. 结构不同，不只是字段多少</b></p>
 * <p>管理端（T02）是扁平列表：项目名、编码、介绍、主推年度、排序、展示状态。</p>
 * <p>学员端（S02「考试项目与年度科目」）是三层嵌套：项目信息 + 可展示年度 + 当年科目快照
 * + 专业范围 + 对应商品。因此不能靠"从管理端 VO 删几个字段"得到。</p>
 *
 * <p><b>2. 字段会「变异」</b></p>
 * <table border="1">
 *   <caption>管理端字段与学员端展示形态的对应</caption>
 *   <tr><th>管理端字段</th><th>学员端形态</th><th>原因</th></tr>
 *   <tr><td>{@code mainYear: 2026}</td><td>{@code yearLabel: "2026年度"}</td>
 *       <td>拼接规则属于产品定义的展示格式，后端算好可保证多端一致</td></tr>
 *   <tr><td>商品的多个价格</td><td>{@code minPrice: 199.00}</td>
 *       <td>发现页卡片（S01）只展示起价</td></tr>
 *   <tr><td>商品数量（需 count）</td><td>{@code productCount: 5}</td>
 *       <td>避免前端为一个数字再发一次请求</td></tr>
 * </table>
 *
 * <p><b>3. 审计字段绝不能出现</b></p>
 * <p>{@code createdBy}、{@code updatedBy}、{@code createdAt}、{@code updatedAt}、{@code deleted}
 * 一律不进学员端 VO。</p>
 *
 * <h3>规划中的类（按需创建，不要提前铺）</h3>
 * <ul>
 *   <li>{@code ExamProjectPortalVO} —— S02 项目详情（含年度列表、科目快照、专业、商品）</li>
 *   <li>{@code ExamProjectCardVO} —— S01 发现页项目入口卡片（极简：名称、年份标签、起价）</li>
 *   <li>{@code YearOptionVO} —— 可展示年度选项（供切换）</li>
 *   <li>{@code YearSubjectVO} —— 年度科目快照（含 {@code nameSnapshot}）</li>
 *   <li>{@code SpecialtyVO} —— 专业范围</li>
 * </ul>
 *
 * <p>具体字段以 {@code docs/requirements/UE_UI/specs.js} 中 S01/S02 的「页面内容」与
 * 「数据读写」两列为准。</p>
 */
package com.certilearn.exam.vo.portal;
