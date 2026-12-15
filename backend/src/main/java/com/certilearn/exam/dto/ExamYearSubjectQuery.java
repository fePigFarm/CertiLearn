package com.certilearn.exam.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 年度科目列表的查询条件（原型 T05）。
 *
 * <h3>两种进入方式，同一套参数</h3>
 * <p>原型 T05 的路径是 {@code /teaching/exam/years/:id/subjects}，
 * 即「从某个年度下钻看它的科目」。但这一层其实还有另一种用法：
 * 运营想知道「建设工程经济这门课，被哪些年度开过」。</p>
 *
 * <p>两者都靠筛选表达，不需要两套接口：</p>
 * <table border="1">
 *   <caption>常见查询组合</caption>
 *   <tr><th>场景</th><th>传什么</th></tr>
 *   <tr><td>某年度的科目列表（下钻）</td><td>{@code projectYearId}</td></tr>
 *   <tr><td>某科目被哪些年度引用</td><td>{@code subjectId}</td></tr>
 *   <tr><td>所有专业科目</td><td>{@code isSpecialty=true}</td></tr>
 *   <tr><td>按名称搜索</td><td>{@code keyword}</td></tr>
 * </table>
 *
 * <h3>{@code keyword} 搜的是「快照名称」</h3>
 * <p>注意搜的是本表的 {@code name_snapshot}，不是 {@code exam_subject.name}。</p>
 * <p>这个选择很关键：年度科目存快照的目的就是「历史年度显示当年的叫法」。
 * 如果搜科目主表的当前名称，会出现「搜新名字却搜出 2024 年的旧名字记录」的矛盾。</p>
 *
 * <p>代价是：科目改名后，用新名字搜不到历史年度。但这符合语义 ——
 * 那些年度当年确实叫旧名字。</p>
 */
@Data
public class ExamYearSubjectQuery implements Serializable {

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
     * 按所属年度筛选，为空表示不限。
     *
     * <p>从年度页下钻时由前端带入。对应本表的 {@code project_year_id}，
     * 是普通筛选条件，因此 Wrapper 就能表达，不需要联查。</p>
     */
    @Positive(message = "年度ID必须大于 0")
    private Long projectYearId;

    /**
     * 按基础科目筛选，为空表示不限。
     *
     * <p>用途：查「这门课被哪些年度开过」。删除科目前的引用检查也依赖这个方向，
     * 但那个在 Mapper 里用 EXISTS 做，不走列表查询。</p>
     */
    @Positive(message = "科目ID必须大于 0")
    private Long subjectId;

    /**
     * 关键字，模糊匹配<b>年度科目名称快照</b>。
     *
     * <p>为什么不连编码一起搜：本表没有编码列。
     * 科目编码在 {@code exam_subject} 上，属于另一张表 ——
     * 若真需要按编码搜索，就得改成 JOIN，那是另一个决策。</p>
     */
    @Size(max = 100, message = "关键字不能超过 100 个字符")
    private String keyword;

    /**
     * 按分类筛选：{@code true} 只要专业科目，{@code false} 只要公共科目，空表示不限。
     *
     * <p>用包装类型 {@code Boolean} 而不是 {@code boolean}：
     * 基本类型无法表达「不筛选」，传 false 会被当成「只要公共科目」。</p>
     */
    private Boolean isSpecialty;

    /** 按展示状态筛选：ENABLED / DISABLED，为空表示不限 */
    private String status;
}
