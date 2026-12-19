package com.certilearn.exam.vo.admin;

import com.certilearn.common.jackson.JsonLongToString;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 专业方向视图对象 —— <b>管理端专用</b>（原型 T06）。
 *
 * <h3>对照原型的列</h3>
 * <table border="1">
 *   <caption>T06 列表的四列</caption>
 *   <tr><th>原型列</th><th>本 VO 的字段</th></tr>
 *   <tr><td>专业名称</td><td>{@code name} + {@code code}（副标题）</td></tr>
 *   <tr><td>年度科目</td><td>{@code yearSubjectName} + {@code examYear} + {@code projectName}</td></tr>
 *   <tr><td>状态</td><td>{@code status}</td></tr>
 * </table>
 *
 * <h3>为什么把三层父级信息都返回</h3>
 * <p>「专业」这个名字本身很容易重复 —— 「建筑工程」在多个科目、多个项目下都可能出现。
 * 只给 {@code yearSubjectName} 的话，运营看到两个「建筑工程」，分不清哪个是
 * 一级建造师的、哪个是二级建造师的。</p>
 *
 * <p>所以把「项目 · 年度 · 科目」三层上下文都带上：</p>
 * <pre>
 * 建筑工程
 * 一级建造师 · 2026 · 专业工程管理与实务
 * </pre>
 *
 * <h3>为什么返回 {@code yearSubjectIsSpecialty}</h3>
 * <p>正常数据一定是 {@code true}（Service 会拦），但历史脏数据或直接改库
 * 可能产生 {@code false}。把它暴露出来，运营在列表里就能看到
 * 「这个专业居然挂在公共科目下」，便于发现和清理。</p>
 *
 * <p>这比在后端悄悄过滤掉更实用 —— <b>隐藏问题不如暴露问题</b>。</p>
 */
@Data
public class ExamSpecialtyAdminVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 专业ID */
    @JsonLongToString
    private Long id;

    /** 所属年度科目ID */
    @JsonLongToString
    private Long yearSubjectId;

    /** 专业名称，如：建筑工程 */
    private String name;

    /** 专业编码，同一科目内唯一；可为空 */
    private String code;

    /** 所属年度科目的名称快照，如：专业工程管理与实务 */
    private String yearSubjectName;

    /**
     * 父级年度科目是否为专业科目。
     *
     * <p>正常应为 {@code true}。为 {@code false} 说明是脏数据。</p>
     */
    private Boolean yearSubjectIsSpecialty;

    /** 所属项目ID */
    @JsonLongToString
    private Long projectId;

    /** 所属项目名称 */
    private String projectName;

    /** 考试年度，如 2026 */
    private Integer examYear;

    /** 展示状态码：ENABLED / DISABLED */
    private String status;

    /** 创建人ID */
    @JsonLongToString
    private Long createdBy;

    /** 更新人ID */
    @JsonLongToString
    private Long updatedBy;

    /** 创建人显示名：昵称优先，为空时用账号；用户已删除时为 null */
    private String createdByName;

    /** 更新人显示名：昵称优先，为空时用账号；用户已删除时为 null */
    private String updatedByName;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 更新时间 */
    private LocalDateTime updatedAt;
}
