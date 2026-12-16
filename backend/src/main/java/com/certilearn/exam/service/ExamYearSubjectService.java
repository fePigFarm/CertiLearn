package com.certilearn.exam.service;

import com.certilearn.common.result.PageResult;
import com.certilearn.exam.dto.ExamYearSubjectQuery;
import com.certilearn.exam.dto.ExamYearSubjectSaveDTO;
import com.certilearn.exam.vo.admin.ExamYearSubjectAdminVO;

/**
 * 年度科目业务服务（管理端，原型 T05）。
 *
 * <h3>这一层的价值：把三条跨表规则串起来</h3>
 * <p>{@code exam_year_subject} 是一张关联表，它的正确性完全依赖「关联双方是否匹配」。
 * 三条规则数据库都表达不了，只能在这里做：</p>
 *
 * <ol>
 *   <li><b>年度和科目必须属于同一项目</b> —— 涉及 {@code exam_project_year.project_id}
 *       与 {@code exam_subject.project_id} 的比较，跨两张表，没有外键可依赖</li>
 *   <li><b>同一年的同一门课只能挂一次</b> —— 有唯一索引兜底，但应用层要给出友好提示</li>
 *   <li><b>被专业引用时不能删除</b> —— {@code exam_specialty} 从属于年度科目</li>
 * </ol>
 *
 * <h3>为什么 {@code nameSnapshot} 由调用方传，不由 Service 自动取</h3>
 * <p>服务端完全可以在创建时自动读 {@code exam_subject.name} 填进去。但那样
 * 就剥夺了「本年度单独命名」的能力 —— 而原型 T05 明确提供了这个输入框。</p>
 *
 * <p>所以这里的职责是「校验 + 保存」，不是「覆盖用户输入」。</p>
 */
public interface ExamYearSubjectService {

    /**
     * 分页查询年度科目列表（平铺，支持按年度/科目下钻）。
     *
     * <p>返回的 VO 已包含项目名、考试年度、基础科目名 —— 由一次联查取回，
     * 不会产生 N+1。</p>
     *
     * @param query 查询条件与分页参数
     * @return 分页结果
     * @throws com.certilearn.common.exception.BizException 状态取值非法时抛 400
     */
    PageResult<ExamYearSubjectAdminVO> page(ExamYearSubjectQuery query);

    /**
     * 查询单个年度科目的详情。
     *
     * @param id 年度科目ID
     * @return 详情，含项目名、年度、基础科目名
     * @throws com.certilearn.common.exception.BizException
     *         id 非法抛 400；记录不存在抛 404
     */
    ExamYearSubjectAdminVO detail(Long id);

    /**
     * 在某个年度下添加科目。
     *
     * @param dto 关联信息
     * @return 新建记录的ID
     * @throws com.certilearn.common.exception.BizException
     *         状态值非法抛 400；年度或科目不存在抛 404；
     *         两者不属于同一项目抛 409；该年度已有此科目抛 409
     */
    Long create(ExamYearSubjectSaveDTO dto);

    /**
     * 修改年度科目。
     *
     * <p>允许改名快照、调整排序与分类，但<b>换年度或换科目会重新校验同项目</b>。</p>
     *
     * <p>必填字段须完整提交；{@code description} 为 null 或省略时清空。</p>
     *
     * @param id  年度科目ID（以路径参数为准）
     * @param dto 关联信息
     * @throws com.certilearn.common.exception.BizException
     *         id 非法抛 400；记录/年度/科目不存在抛 404；
     *         跨项目或重复关联抛 409
     */
    void update(Long id, ExamYearSubjectSaveDTO dto);

    /**
     * 从年度中移除科目（逻辑删除）。
     *
     * <p>被专业引用时拒绝 —— 专业从属于年度科目，直接删除会留下孤儿记录。</p>
     *
     * <p>删除后允许重新添加同一门课（唯一索引的 {@code active_unique} 生成列
     * 保证已删除的历史不占用组合键）。</p>
     *
     * @param id 年度科目ID
     * @throws com.certilearn.common.exception.BizException
     *         id 非法抛 400；记录不存在抛 404；被专业引用抛 409
     */
    void delete(Long id);
}
