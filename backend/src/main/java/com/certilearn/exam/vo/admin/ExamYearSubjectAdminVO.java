package com.certilearn.exam.vo.admin;

import com.certilearn.common.jackson.JsonLongToString;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 年度科目视图对象 —— <b>管理端专用</b>（原型 T05）。
 *
 * <h3>对照原型的列</h3>
 * <table border="1">
 *   <caption>T05 列表的六列</caption>
 *   <tr><th>原型列</th><th>本 VO 的字段</th></tr>
 *   <tr><td>年度科目</td>
 *       <td>{@code nameSnapshot}（主标题）+ {@code subjectName}（副标题）</td></tr>
 *   <tr><td>项目与年度</td><td>{@code projectName} + {@code examYear}</td></tr>
 *   <tr><td>分类</td><td>{@code isSpecialty} + {@code specialtyLabel}</td></tr>
 *   <tr><td>状态</td><td>{@code status}</td></tr>
 * </table>
 *
 * <h3>为什么有 {@code specialtyLabel}</h3>
 * <p>这和科目模块的取舍不同 —— 那里只有「启用/停用」两个值，前端映射成本极低，
 * 所以没加 {@code statusLabel}。这里的分类要显示成「公共科目/专业科目」，
 * 虽然也只有两个值，但它是<b>业务术语</b>，且运营看到的文案可能随产品调整
 * （比如改成「公共课/专业课」）。放在后端一处维护，避免前端三个端各写一份。</p>
 *
 * <h3>为什么同时给 {@code projectId} 和 {@code examYear}</h3>
 * <p>前端可能需要「点击项目名跳到项目页」或「点击年度跳到该年度」。
 * 只给名字是跳转不了的。{@code examYear} 是年份数值（2026），不是 ID，
 * 但配合 {@code projectId} 足以定位。</p>
 *
 * <h3>{@code nameSnapshot} 和 {@code subjectName} 都返回</h3>
 * <p>两者含义不同，不能只留一个：</p>
 * <ul>
 *   <li>{@code nameSnapshot} —— 这个年度展示用的名字，可能是当年的旧叫法</li>
 *   <li>{@code subjectName} —— 基础科目当前名，用于让运营认出「这是哪门课」</li>
 * </ul>
 * <p>科目被删除时 {@code subjectName} 为 null，但 {@code nameSnapshot} 仍在 ——
 * 这正是快照存在的意义。</p>
 */
@Data
public class ExamYearSubjectAdminVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 年度科目ID */
    @JsonLongToString
    private Long id;

    /** 所属项目考试年度ID */
    @JsonLongToString
    private Long projectYearId;

    /** 关联的基础科目ID */
    @JsonLongToString
    private Long subjectId;

    /** 当年科目名称快照（列表主标题） */
    private String nameSnapshot;

    /**
     * 基础科目当前名称（列表副标题）。
     *
     * <p>科目被逻辑删除时为 null。</p>
     */
    private String subjectName;

    /** 所属项目ID，便于前端跳转 */
    @JsonLongToString
    private Long projectId;

    /**
     * 所属项目名称。
     *
     * <p>项目被逻辑删除时为 null，前端应展示兜底文案。</p>
     */
    private String projectName;

    /** 考试年度，如 2026 */
    private Integer examYear;

    /**
     * 是否专业科目。
     *
     * <p>{@code true} 专业科目、{@code false} 公共科目。
     * 专业科目才会在下一层挂专业方向（原型 T06）。</p>
     */
    private Boolean isSpecialty;

    /** 分类的中文标签：专业科目 / 公共科目 */
    private String specialtyLabel;

    /** 排序值 */
    private Integer sort;

    /** 本年度科目说明 */
    private String description;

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
