package com.certilearn.exam.mapper.result;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 年度科目 + 年度 + 项目 + 基础科目的联查结果，供 T05 列表使用。
 *
 * <h3>为什么这次用 JOIN，而科目模块用「批量补查」</h3>
 * <p>两者都只需要展示关联字段、不需要按关联字段筛选，但关联的<b>数量</b>不同：</p>
 *
 * <table border="1">
 *   <caption>对比</caption>
 *   <tr><th>模块</th><th>要补的关联字段</th><th>批量补查需要几次查询</th><th>选择</th></tr>
 *   <tr><td>考试科目</td><td>项目名、项目编码（同属 1 张表）</td>
 *       <td>1 次 {@code IN}</td><td>批量补查</td></tr>
 *   <tr><td><b>年度科目</b></td>
 *       <td>年度值 + 项目名（{@code project_year} → {@code project} 两级）<br>
 *           基础科目名（{@code subject}）</td>
 *       <td>2~3 次 {@code IN} + 两段内存映射代码</td>
 *       <td><b>JOIN</b></td></tr>
 * </table>
 *
 * <p><b>判断依据不是「能不能 JOIN」，而是「哪种代码更少、更不容易错」。</b>
 * 一个关联字段用 {@code IN} 补查很轻；三个关联字段分布在三条链路上时，
 * 补查代码会膨胀成三段 stream + 三个 Map，反而比一段 SQL 难读。</p>
 *
 * <h3>字段来源</h3>
 * <table border="1">
 *   <caption>哪个字段来自哪张表</caption>
 *   <tr><th>表</th><th>取的字段</th></tr>
 *   <tr><td>{@code exam_year_subject}</td>
 *       <td>id、project_year_id、subject_id、name_snapshot、sort、is_specialty、
 *           description、status、审计字段</td></tr>
 *   <tr><td>{@code exam_project_year}</td><td>exam_year</td></tr>
 *   <tr><td>{@code exam_project}</td><td>project_id、project_name</td></tr>
 *   <tr><td>{@code exam_subject}</td><td>subject_name（基础科目当前名称）</td></tr>
 * </table>
 *
 * <h3>{@code subjectName} 和 {@code nameSnapshot} 同时存在，会冲突吗</h3>
 * <p>不冲突，两者用途不同：</p>
 * <ul>
 *   <li>{@code nameSnapshot} —— 这个年度<b>展示</b>用的名字（可能是当年的旧叫法）</li>
 *   <li>{@code subjectName} —— 基础科目<b>当前</b>的名字，用于让运营知道
 *       「这条记录关联的是哪门课」，类似原型里的副标题</li>
 * </ul>
 *
 * <p>原型 T05 第一列就是 {@code rowMain(a.name, labelFor(subjects, a.subject))}——
 * 主标题是年度科目名，副标题是基础科目名。所以两个都要。</p>
 */
@Data
public class ExamYearSubjectWithDetail implements Serializable {

    private static final long serialVersionUID = 1L;

    // ---- 来自 exam_year_subject ----

    /** 年度科目ID */
    private Long id;

    /** 所属项目考试年度ID */
    private Long projectYearId;

    /** 关联的基础科目ID */
    private Long subjectId;

    /** 当年科目名称快照 */
    private String nameSnapshot;

    /** 排序值 */
    private Integer sort;

    /** 是否专业科目 */
    private Boolean isSpecialty;

    /** 本年度科目说明 */
    private String description;

    /** 展示状态 */
    private String status;

    /** 创建人ID */
    private Long createdBy;

    /** 更新人ID */
    private Long updatedBy;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 更新时间 */
    private LocalDateTime updatedAt;

    // ---- 来自 exam_project_year ----

    /**
     * 考试年度，如 2026。
     *
     * <p>注意这是 {@code Integer} 而不是 ID —— 它是年份数值，不是标识符。</p>
     */
    private Integer examYear;

    // ---- 来自 exam_project ----

    /** 所属项目ID（比年度表的 project_id 多一级，但前端可能需要按项目跳转） */
    private Long projectId;

    /**
     * 所属项目名称。
     *
     * <p>项目被逻辑删除时为 null，前端应展示兜底文案。</p>
     */
    private String projectName;

    // ---- 来自 exam_subject ----

    /**
     * 基础科目当前名称。
     *
     * <p>用于列表副标题，让运营知道这条年度科目背后是哪门课。
     * 科目被删除时为 null。</p>
     */
    private String subjectName;
}
