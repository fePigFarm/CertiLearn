package com.certilearn.exam.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 考试科目新增 / 修改的请求参数。
 *
 * <h3>为什么 {@code projectId} 在请求体里</h3>
 * <p>科目表单要能选择「所属项目」（原型 T04 的字段列表第一项就是项目）。
 * 从项目页跳转过来时前端可以预填，但最终以提交值为准。</p>
 *
 * <p>这和安全无关 —— 字段放 URL 或 body，攻击者用 Postman 都能改。
 * 真正起作用的是 Service 校验「该项目是否存在」，
 * 以及将来接入登录后的数据权限。见 {@code ExamSubjectService#create}。</p>
 *
 * <h3>修改时能不能换项目</h3>
 * <p>原型规则：<b>「被年度引用的基础科目不可无提示破坏关联」</b>。</p>
 * <p>原因：年度科目（{@code exam_year_subject}）挂在某个年度下，
 * 而年度又属于某个项目。如果科目从项目 A 换到项目 B，
 * 那些引用它的年度科目仍然属于项目 A 的年度 —— 就会出现
 * 「项目 A 的 2026 年度里，挂着一门属于项目 B 的科目」。</p>
 *
 * <p>所以这个校验必须放在 Service（要查库），DTO 只负责传输 {@code projectId}。
 * 判断逻辑与年度模块的「已有年度科目，无法更换所属项目」互为镜像。</p>
 */
@Data
public class ExamSubjectSaveDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 兼容已有调用；新增/修改均忽略，以生成 ID 或路径 ID 为准。 */
    private Long id;

    /**
     * 所属考试项目 ID。必填。
     *
     * <p>Service 会校验该项目存在且未删除 —— 表上没有物理外键，
     * 孤立的 {@code project_id} 是能插进去的。</p>
     */
    @NotNull(message = "所属项目不能为空")
    @Positive(message = "所属项目ID必须大于 0")
    private Long projectId;

    /** 科目名称，如：建设工程经济 */
    @NotBlank(message = "科目名称不能为空")
    @Size(max = 100, message = "科目名称不能超过 100 个字符")
    private String name;

    /**
     * 科目编码。可为空。
     *
     * <p>非空时由数据库唯一索引 {@code uk_project_code(project_id, code)} 兜底，
     * 重复会被 {@code DuplicateKeyException} 捕获并返回 409。
     * Service 里还会做一次预检查，给出「该项目下编码已存在」这样的友好提示。</p>
     */
    @Size(max = 50, message = "科目编码不能超过 50 个字符")
    private String code;

    /**
     * 科目描述。可为空，且支持<b>清空</b>。
     *
     * <p>对应实体上 {@code @TableField(updateStrategy = FieldStrategy.ALWAYS)}：
     * 传 null 就是清空。因此调用方必须遵守「全量提交」约定，
     * 不能只传想改的字段。</p>
     */
    @Size(max = 500, message = "科目描述不能超过 500 个字符")
    private String description;

    /**
     * 展示状态：ENABLED / DISABLED。
     *
     * <p>取值合法性由 Service 用 {@code DisplayStatus.isValid} 校验，
     * 不用 {@code @Pattern} —— 那等于把枚举取值抄第二遍，枚举新增值时容易漏改。</p>
     */
    @NotBlank(message = "展示状态不能为空")
    @Size(max = 20, message = "展示状态长度不能超过 20")
    private String status;
}
