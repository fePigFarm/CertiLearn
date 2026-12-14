package com.certilearn.exam.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 考试科目列表的查询条件。
 *
 * <h3>为什么又是分页</h3>
 * <p>科目数量 = 项目数 × 每项目科目数。单个项目通常 3~10 门，
 * 但平铺列表要跨项目展示（原型 T04 有「所属项目」列），总量会随项目增长，
 * 所以和年度一样按大场景设计：分页 + {@code projectId} 筛选。</p>
 *
 * <p>从项目页跳过来时带 {@code projectId}，看全部科目时留空。</p>
 *
 * <h3>{@code keyword} 只搜科目，不搜项目名</h3>
 * <p>这点和 {@link ExamProjectYearQuery} 不同：年度列表的关键字是去搜<b>所属项目名</b>
 * （因为年度本身只有一个数字，没什么可搜的）。而科目本身有名称和编码，
 * 运营的真实诉求是"找安全生产法这门课"，所以关键字落在本表的两列上。</p>
 *
 * <p>这个差别直接决定 SQL 复杂度：<b>关键字只搜本表，就不需要联查</b>。
 * 只有当确实需要"按项目名搜索科目"时，才需要补 JOIN。</p>
 */
@Data
public class ExamSubjectQuery implements Serializable {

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
     * 按所属项目筛选，为空表示不限。
     *
     * <p>普通筛选条件，不是身份标识。它对应本表的 {@code project_id} 列，
     * 因此用 Wrapper 就能加条件，不需要联查。</p>
     */
    @Positive(message = "所属项目ID必须大于 0")
    private Long projectId;

    /**
     * 关键字，同时匹配<b>科目名称</b>与<b>科目编码</b>（模糊）。
     *
     * <p>实现时务必用 {@code and(w -> ...)} 把两个 OR 条件包起来，
     * 否则会变成 {@code project_id = ? AND name LIKE ? OR code LIKE ?}，
     * 项目条件被 OR 绕过，查出别的项目的科目。</p>
     */
    @Size(max = 100, message = "关键字不能超过 100 个字符")
    private String keyword;

    /** 按展示状态筛选：ENABLED / DISABLED，为空表示不限 */
    private String status;
}
