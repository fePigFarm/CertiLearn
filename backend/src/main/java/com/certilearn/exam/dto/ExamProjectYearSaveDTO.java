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
 * 项目考试年度新增 / 修改的请求参数。
 *
 * <h3>为什么 {@code projectId} 在请求体里（曾经不在）</h3>
 * <p>早前假设「年度只能在某个项目页面里创建」，所以项目ID从路径取，DTO 里不放。
 * 但原型 T03 的表单是<b>可以选择所属项目</b>的（平铺列表页，不是项目详情页的子区域），
 * 因此项目ID必须作为表单字段提交。</p>
 *
 * <p><b>这不是安全退步。</b> 安全性从来不取决于「字段藏在 URL 还是 body」——
 * 攻击者用 Postman 两边都能改。真正起作用的是服务端校验：
 * 项目是否存在（{@link com.certilearn.exam.service.ExamProjectYearService#create} 里做），
 * 以及未来接入登录后「当前用户是否有权操作该项目」。</p>
 *
 * <p>之前的想法错在把「代码组织上的便利」当成了「安全机制」。</p>
 *
 * <p>修改时允许换项目，但已有有效年度科目引用时禁止更换，由 Service 校验。
 * PUT 须提交全部必填字段；可选 description 省略或为 null 时清空。</p>
 */
@Data
public class ExamProjectYearSaveDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 兼容已有调用；新增/修改均忽略，以生成ID或路径ID为准。 */
    private Long id;

    /**
     * 所属考试项目ID。
     *
     * <p>必填。Service 会校验该项目存在，且未删除。</p>
     */
    @NotNull(message = "所属项目不能为空")
    @Positive(message = "所属项目ID必须大于 0")
    private Long projectId;

    /**
     * 考试年度，如 2026。
     *
     * <p>与 {@code projectId} 组合唯一，由 Service 按组合条件校验。</p>
     */
    @NotNull(message = "考试年度不能为空")
    @Min(value = 2000, message = "考试年度不能早于 2000")
    @Max(value = 2100, message = "考试年度不能晚于 2100")
    private Integer examYear;

    /**
     * 报名状态：NOT_STARTED / IN_PROGRESS / FINISHED。
     *
     * <p>取值合法性由 Service 用 {@code EnrollmentStatus.isValid} 校验，
     * 不用 {@code @Pattern}——那等于把枚举取值抄第二遍，枚举新增值时容易漏改。</p>
     */
    @NotBlank(message = "报名状态不能为空")
    @Size(max = 20, message = "报名状态长度不能超过 20")
    private String enrollmentStatus;

    /** 年度说明 */
    @Size(max = 500, message = "年度说明不能超过 500 个字符")
    private String description;

    /**
     * 展示状态：ENABLED / DISABLED。
     *
     * <p>取值合法性由 Service 用 {@code DisplayStatus.isValid} 校验。</p>
     */
    @NotBlank(message = "展示状态不能为空")
    @Size(max = 20, message = "展示状态长度不能超过 20")
    private String displayStatus;
}
