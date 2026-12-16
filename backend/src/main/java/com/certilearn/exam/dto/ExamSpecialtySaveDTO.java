package com.certilearn.exam.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 专业方向新增 / 修改的请求参数（原型 T06）。
 *
 * <h3>字段很少，但有一条隐含规则</h3>
 * <p>表单只有「年度科目 + 名称 + 编码 + 状态」，看起来简单。
 * 但 {@code yearSubjectId} 指向的年度科目<b>必须是专业科目</b>，
 * 否则会出现「建设工程经济 · 建筑工程」这种荒谬组合。</p>
 *
 * <p>这条规则数据库表达不了（要跨表读 {@code is_specialty}），
 * 必须由 Service 校验。DTO 只负责传输 ID。</p>
 *
 * <h3>为什么没有 description</h3>
 * <p>表里确实没有这个字段 —— 原型 T06 的字段列表也只有
 * 「专业名称、编码、年度科目、展示状态」四项。</p>
 *
 * <p>「引用说明」在原型里是<b>只读展示</b>（说明该专业被哪些课程版本使用），
 * 不是可编辑字段。将来若要做，应该是一个查询接口而不是本 DTO 的属性。</p>
 */
@Data
public class ExamSpecialtySaveDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 兼容已有调用；新增/修改均忽略，以生成 ID 或路径 ID 为准 */
    private Long id;

    /**
     * 所属年度科目 ID。必填。
     *
     * <p>Service 会校验：该年度科目存在、未删除，且 {@code is_specialty = true}。</p>
     */
    @NotNull(message = "所属年度科目不能为空")
    @Positive(message = "年度科目ID必须大于 0")
    private Long yearSubjectId;

    /** 专业名称，如：建筑工程 */
    @NotBlank(message = "专业名称不能为空")
    @Size(max = 100, message = "专业名称不能超过 100 个字符")
    private String name;

    /**
     * 专业编码。可为空。
     *
     * <p>非空时由唯一索引 {@code uk_subject_code(year_subject_id, code)} 兜底。
     * Service 会做预检给出友好提示，并发时由索引拦下转成 409。</p>
     */
    @Size(max = 50, message = "专业编码不能超过 50 个字符")
    private String code;

    /**
     * 展示状态：ENABLED / DISABLED。
     *
     * <p>取值合法性由 Service 用 {@code DisplayStatus.isValid} 校验。</p>
     */
    @NotBlank(message = "展示状态不能为空")
    @Size(max = 20, message = "展示状态长度不能超过 20 个字符")
    private String status;
}
