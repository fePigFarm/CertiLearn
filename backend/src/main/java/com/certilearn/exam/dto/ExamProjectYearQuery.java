package com.certilearn.exam.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 项目考试年度的列表查询条件。
 *
 * <h3>为什么这里和 {@code ExamProjectQuery} 一样有分页参数</h3>
 * <p>年度列表是<b>跨项目的平铺列表</b>（对应原型 T03 的「所属项目」列），
 * 数据量等于「项目数 × 每个项目的年度数」，会随项目增加持续增长。</p>
 *
 * <p>这和「只在某个项目下看年度」是两个不同的场景。后者数据量有天然上限
 * （一年一条），本来不需要分页；但既然接口要同时服务两种场景，
 * <b>统一按大场景（全部年度）来设计</b>，用 {@code projectId} 筛选即可收窄范围。</p>
 *
 * <p>判断依据：<b>接口的容量按最大使用场景设计，不要按最省事的场景设计。</b></p>
 */
@Data
public class ExamProjectYearQuery implements Serializable {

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
     * <p>前端从项目页跳转过来时会带上这个值，看全部年度时留空。
     * 它只是一个<b>普通筛选条件</b>，和「按状态筛选」地位相同，
     * 不再是路径上必须存在的身份标识。</p>
     */
    @Positive(message = "所属项目ID必须大于 0")
    private Long projectId;

    /**
     * 关键字，匹配<b>所属项目的名称或编码</b>。
     *
     * <p>项目名/编码用关键字，年份由 examYear 精确筛选。</p>
     */
    @Size(max = 100, message = "关键字不能超过 100 个字符")
    private String keyword;

    /** 按考试年度精确筛选，为空表示不限 */
    @Min(value = 2000, message = "考试年度不能早于 2000")
    @Max(value = 2100, message = "考试年度不能晚于 2100")
    private Integer examYear;

    /** 按报名状态筛选，为空表示不限 */
    private String enrollmentStatus;

    /** 按展示状态筛选，为空表示不限 */
    private String displayStatus;
}
