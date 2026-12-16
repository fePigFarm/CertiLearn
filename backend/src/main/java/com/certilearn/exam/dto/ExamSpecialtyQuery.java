package com.certilearn.exam.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 专业方向列表的查询条件（原型 T06）。
 *
 * <h3>为什么有分页</h3>
 * <p>单个专业科目的专业方向通常只有 3~10 个（一建的实务科目有 10 个专业）。
 * 看起来不需要分页。但 T06 的列表同样是<b>平铺</b>的：</p>
 *
 * <ul>
 *   <li>「从年度科目下钻」只是其中一种用法，靠 {@code yearSubjectId} 筛</li>
 *   <li>运营也会想「所有建筑工程专业分布在哪些科目下」—— 跨科目查看</li>
 * </ul>
 *
 * <p>加上专业数量 = 科目数 × 每科目专业数，会随业务增长，所以按大场景设计：
 * 分页 + 可选筛选。这和前面几个模块的思路一致。</p>
 *
 * <h3>{@code keyword} 搜专业名与编码</h3>
 * <p>两者都在本表，所以这个查询不需要为了筛选而 JOIN ——
 * JOIN 只用在了「显示父级信息」上。</p>
 */
@Data
public class ExamSpecialtyQuery implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 页码，从 1 开始 */
    @NotNull(message = "页码不能为空")
    @Min(value = 1, message = "页码不能小于 1")
    private Long pageNum = 1L;

    /** 每页条数，上限 100 */
    @NotNull(message = "每页条数不能为空")
    @Min(value = 1, message = "每页条数不能小于 1")
    @Max(value = 100, message = "每页条数不能超过 100")
    private Long pageSize = 10L;

    /**
     * 按所属年度科目筛选，为空表示不限。
     *
     * <p>从 T05 的「查看专业」下钻时由前端带入。对应本表的
     * {@code year_subject_id}，是普通筛选条件。</p>
     */
    @Positive(message = "年度科目ID必须大于 0")
    private Long yearSubjectId;

    /**
     * 关键字，同时匹配<b>专业名称</b>与<b>专业编码</b>（模糊）。
     *
     * <p>实现时必须用 {@code and(w -> ...)} 包住 OR，
     * 否则 {@code yearSubjectId = ? AND name LIKE ? OR code LIKE ?}
     * 会让科目条件被 OR 绕过。</p>
     */
    @Size(max = 100, message = "关键字不能超过 100 个字符")
    private String keyword;

    /** 按展示状态筛选：ENABLED / DISABLED，为空表示不限 */
    private String status;
}
