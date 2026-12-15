package com.certilearn.exam.mapper.result;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 年度 + 所属项目的联查结果，供 Mapper 的 JOIN 查询返回。
 *
 * <h3>为什么需要这个类，而不是直接用 entity</h3>
 * <p>平铺列表要显示「所属项目」的名称和编码，还要支持<b>按项目名搜索</b>。
 * 这两件事都无法只靠 {@code exam_project_year} 一张表完成：</p>
 * <ul>
 *   <li>显示项目名 → 需要读取 {@code exam_project}</li>
 *   <li>按项目名搜索 → 本实现选择 JOIN 处理跨表筛选</li>
 * </ul>
 *
 * <p>不把项目名称混进年度 entity，而是另建查询结果载体；
 * 这是职责划分，不是说技术上无法为 entity 添加非表字段。</p>
 *
 * <h3>为什么叫 result 而不是 entity 或 vo</h3>
 * <table border="1">
 *   <caption>三者定位</caption>
 *   <tr><th>类型</th><th>对应什么</th><th>能否跨层</th></tr>
 *   <tr><td>entity</td><td>一张表</td><td>Service 内部</td></tr>
 *   <tr><td><b>result</b>（本类）</td><td>一条 SQL 的结果集</td><td><b>只在 Mapper 与 Service 之间</b></td></tr>
 *   <tr><td>vo</td><td>一个接口的响应</td><td>出网关</td></tr>
 * </table>
 *
 * <p>不直接让 Mapper 返回 VO 的原因：VO 是接口契约，会随前端需求变化；
 * 让它绑死在 SQL 结果上，改一处 VO 就要回头看 SQL。分开后两边的演变互不干扰。</p>
 *
 * <h3>字段说明</h3>
 * <p>前 10 个是 {@code exam_project_year} 的原始列，后 3 个来自 JOIN 的
 * {@code exam_project}。字段映射由 XML resultMap 显式声明。</p>
 */
@Data
public class ExamProjectYearWithProject implements Serializable {

    private static final long serialVersionUID = 1L;

    // ---- 来自 exam_project_year ----

    /** 年度ID */
    private Long id;

    /** 所属项目ID */
    private Long projectId;

    /** 考试年度，如 2026 */
    private Integer examYear;

    /** 报名状态码 */
    private String enrollmentStatus;

    /** 年度说明 */
    private String description;

    /** 展示状态码 */
    private String displayStatus;

    /** 创建人ID */
    private Long createdBy;

    /** 更新人ID */
    private Long updatedBy;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 更新时间 */
    private LocalDateTime updatedAt;

    // ---- 来自 exam_project（JOIN） ----

    /**
     * 所属项目名称。
     *
     * <p>LEFT JOIN 且项目被逻辑删除时为 null，前端需兜底展示。</p>
     */
    private String projectName;

    /** 所属项目编码 */
    private String projectCode;

    /**
     * 所属项目的主推年度，用于计算 {@code isMainYear}。
     *
     * <p>JOIN 时一并取回，避免为每条记录再查一次项目表（N+1 查询）。</p>
     */
    private Integer projectMainYear;
}
