package com.certilearn.exam.mapper.result;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 专业 + 年度科目 + 年度 + 项目的联查结果，供 T06 列表与详情使用。
 *
 * <h3>为什么这次又要 JOIN</h3>
 * <p>原型 T06 的列表第二列是「年度科目」。只返回 {@code yearSubjectId} 的话，
 * 前端拿不到名字，无法展示。而年度科目自己的名称是 {@code name_snapshot}
 * （当年叫法），再往上一层还有「项目 · 年度」的上下文。</p>
 *
 * <p>链路是：专业 → 年度科目 → 年度 → 项目，<b>三级</b>。
 * 用批量补查要写三段 stream + 三个 Map，代码量反而超过一段 SQL。</p>
 *
 * <h3>字段来源</h3>
 * <table border="1">
 *   <caption>哪个字段来自哪张表</caption>
 *   <tr><th>表</th><th>字段</th></tr>
 *   <tr><td>{@code exam_specialty}</td>
 *       <td>id、year_subject_id、name、code、status、审计字段</td></tr>
 *   <tr><td>{@code exam_year_subject}</td>
 *       <td>name_snapshot（作为副标题）、is_specialty</td></tr>
 *   <tr><td>{@code exam_project_year}</td><td>exam_year</td></tr>
 *   <tr><td>{@code exam_project}</td><td>project_id、project_name</td></tr>
 * </table>
 */
@Data
public class ExamSpecialtyWithDetail implements Serializable {

    private static final long serialVersionUID = 1L;

    // ---- 来自 exam_specialty ----

    /** 专业ID */
    private Long id;

    /** 所属年度科目ID */
    private Long yearSubjectId;

    /** 专业名称 */
    private String name;

    /** 专业编码 */
    private String code;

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

    // ---- 来自 exam_year_subject ----

    /**
     * 所属年度科目的名称快照，如「专业工程管理与实务」。
     *
     * <p>年度科目被删除时为 null。</p>
     */
    private String yearSubjectName;

    /**
     * 父级年度科目是否为专业科目。
     *
     * <p>正常数据一定是 {@code true}（Service 会拦），但历史数据和直接
     * 改库可能产生 {@code false}。列表里展示出来便于运营发现脏数据。</p>
     */
    private Boolean yearSubjectIsSpecialty;

    // ---- 来自 exam_project_year ----

    /** 考试年度，如 2026 */
    private Integer examYear;

    // ---- 来自 exam_project ----

    /** 所属项目ID */
    private Long projectId;

    /** 所属项目名称 */
    private String projectName;
}
