package com.certilearn.exam.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 年度科目新增 / 修改的请求参数（原型 T05）。
 *
 * <h3>这个表单只选「年度」和「科目」，项目不在表单里</h3>
 * <p>年度属于某个项目，科目也属于某个项目。用户选了两个 ID 之后，
 * 项目是<b>推导</b>出来的，不是独立填写的字段 —— 否则会出现
 * 「选了项目 A，却挑了项目 B 的科目」这种三方矛盾。</p>
 *
 * <p>推导出来后由 Service 校验<b>两者必须属于同一项目</b>，
 * 这就是原型 T05 的第一条校验规则：「年度和考试科目须属于同一项目」。</p>
 *
 * <pre>
 * 用户选择：  年度 = 一级建造师·2026（属于项目 1001）
 *            科目 = 建设工程经济  （属于项目 1001）  ✅ 通过
 *
 * 用户选择：  年度 = 一级建造师·2026（属于项目 1001）
 *            科目 = 审计          （属于项目 1002）  ❌ 409
 * </pre>
 *
 * <h3>{@code nameSnapshot} 为什么也在表单里</h3>
 * <p>原型 T05 的字段列表里有独立的「年度科目名称」输入框，
 * 交互说明是「首次带入科目名，保存年度独立快照」。</p>
 *
 * <p>拆开看是两件事：</p>
 * <ol>
 *   <li><b>首次填入</b>：选中科目后，前端把 {@code exam_subject.name} 填进这个输入框</li>
 *   <li><b>保存快照</b>：提交什么就存什么，之后与科目主表无关</li>
 * </ol>
 *
 * <p>所以它是必填的，且<b>允许用户改</b> —— 运营可能想让 2026 年显示
 * 「建设工程经济（2026版）」这类修饰，而不影响科目主表和其他年度。</p>
 *
 * <p>这也是为什么它不能由后端自动取 {@code subject.name}：
 * 那样就剥夺了「当年单独命名」的能力，快照退化成了冗余字段。</p>
 *
 * <h3>修改时能改什么</h3>
 * <table border="1">
 *   <caption>字段可否修改</caption>
 *   <tr><th>字段</th><th>可改</th><th>说明</th></tr>
 *   <tr><td>{@code projectYearId}</td><td>⚠️ 谨慎</td>
 *       <td>改年度意味着换到另一年，通常应删了重建。Service 会重新校验同项目</td></tr>
 *   <tr><td>{@code subjectId}</td><td>⚠️ 谨慎</td>
 *       <td>换科目等于换了一门课，语义上更接近「删除+新增」</td></tr>
 *   <tr><td>{@code nameSnapshot}</td><td>✅</td><td>允许；这正是快照的价值</td></tr>
 *   <tr><td>{@code sort} / {@code description} / {@code status}</td><td>✅</td>
 *       <td>常规维护字段</td></tr>
 * </table>
 */
@Data
public class ExamYearSubjectSaveDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 兼容已有调用；新增/修改均忽略，以生成 ID 或路径 ID 为准。 */
    private Long id;

    /**
     * 所属项目考试年度 ID。必填。
     *
     * <p>对应 {@code exam_project_year.id}。Service 会校验该年度存在且未删除。</p>
     */
    @NotNull(message = "所属年度不能为空")
    @Positive(message = "年度ID必须大于 0")
    private Long projectYearId;

    /**
     * 关联的基础科目 ID。必填。
     *
     * <p>对应 {@code exam_subject.id}。Service 会校验：
     * 科目存在且未删除，并且与 {@code projectYearId} 属于同一项目。</p>
     */
    @NotNull(message = "关联科目不能为空")
    @Positive(message = "科目ID必须大于 0")
    private Long subjectId;

    /**
     * 当年科目名称快照。必填。
     *
     * <p>前端选中科目后自动带入 {@code exam_subject.name}，用户可改。
     * 保存后与科目主表脱钩，科目将来改名不影响已保存的年度。</p>
     */
    @NotBlank(message = "年度科目名称不能为空")
    @Size(max = 100, message = "年度科目名称不能超过 100 个字符")
    private String nameSnapshot;

    /** 排序值，越小越靠前。不影响业务逻辑，只影响展示顺序 */
    @Min(value = 0, message = "排序值不能为负数")
    private Integer sort;

    /**
     * 科目分类：{@code true} 专业科目，{@code false} 公共科目。
     *
     * <p>必填 —— 不能靠「有没有挂专业」反推。原型 D03 明确写了
     * 「不能用专业数量推断分类」，因为刚建好还没挂专业的专业课
     * 会和公共课无法区分。</p>
     */
    @NotNull(message = "科目分类不能为空")
    private Boolean isSpecialty;

    /**
     * 本年度科目说明。可为空，且支持<b>清空</b>。
     *
     * <p>对应实体的 {@code FieldStrategy.ALWAYS}：传 null 就是清空。
     * 因此调用方必须全量提交，不能只传想改的字段。</p>
     */
    @Size(max = 500, message = "本年度科目说明不能超过 500 个字符")
    private String description;

    /**
     * 展示状态：ENABLED / DISABLED。
     *
     * <p>取值合法性由 Service 用 {@code DisplayStatus.isValid} 校验。</p>
     */
    @NotBlank(message = "展示状态不能为空")
    @Size(max = 20, message = "展示状态长度不能超过 20 个字符")
    private String status;
}
