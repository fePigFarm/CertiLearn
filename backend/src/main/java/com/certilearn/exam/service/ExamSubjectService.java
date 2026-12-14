package com.certilearn.exam.service;

import com.certilearn.common.result.PageResult;
import com.certilearn.exam.dto.ExamSubjectQuery;
import com.certilearn.exam.dto.ExamSubjectSaveDTO;
import com.certilearn.exam.vo.admin.ExamSubjectAdminVO;

/**
 * 考试科目业务服务（管理端，原型 T04）。
 *
 * <h3>科目在业务里的位置</h3>
 * <pre>
 * 项目 exam_project
 *   ├── 年度 exam_project_year        时间维度：今年考不考
 *   └── 科目 exam_subject             长期档案：这门课本身
 *         ↑
 *    年度科目 exam_year_subject
 *       把「某年的某门科目」连起来，并保存当年的名称快照
 * </pre>
 *
 * <p>所以科目是<b>被引用的主数据</b>，不是从属记录。这决定了本服务最核心的一条规则：
 * 一旦被有效的年度科目引用，就不能换项目、不能删除。</p>
 *
 * <h3>为什么 {@code projectId} 只是字段，不做法定身份</h3>
 * <p>原型 T04 是平铺列表（表格有「所属项目」列、表单能选项目、支持跨项目搜索），
 * 所以 {@code projectId} 是普通筛选条件，归入 {@link ExamSubjectQuery}。</p>
 *
 * <p>安全性不靠「字段放哪」：参数无论放 URL 还是请求体，调用方都能改。
 * 真正起作用的是服务端校验（项目是否存在、编码是否重复、是否已被引用），
 * 以及将来接入登录后的数据权限。</p>
 */
public interface ExamSubjectService {

    /**
     * 分页查询科目列表（平铺，跨项目）。
     *
     * <p>支持按所属项目、科目名/编码关键字、展示状态筛选。
     * 返回的 VO 里带所属项目名称与编码 —— 由 Service 批量补查，不逐条查。</p>
     *
     * @param query 查询条件与分页参数
     * @return 分页结果
     * @throws com.certilearn.common.exception.BizException 状态取值非法时抛 400
     */
    PageResult<ExamSubjectAdminVO> page(ExamSubjectQuery query);

    /**
     * 查询单个科目的详情。
     *
     * @param id 科目ID
     * @return 科目详情，含所属项目名
     * @throws com.certilearn.common.exception.BizException
     *         id 非法抛 400；科目不存在抛 404
     */
    ExamSubjectAdminVO detail(Long id);

    /**
     * 新建科目。
     *
     * @param dto 科目信息，{@code projectId} 必填
     * @return 新建科目的ID
     * @throws com.certilearn.common.exception.BizException
     *         状态值非法抛 400；项目不存在抛 404；同项目下编码已存在抛 409
     */
    Long create(ExamSubjectSaveDTO dto);

    /**
     * 修改科目。
     *
     * <p>允许换项目，但<b>被有效年度科目引用时禁止更换</b> ——
     * 否则那些年度科目会留在原项目的年度下，却指向另一个项目的科目。</p>
     *
     * <p>必填字段须完整提交；{@code description} 为 null 或省略时清空。</p>
     *
     * @param id  科目ID（以路径参数为准，请求体里的 id 会被忽略）
     * @param dto 科目信息
     * @throws com.certilearn.common.exception.BizException
     *         id 非法抛 400；科目或目标项目不存在抛 404；
     *         编码重复或被引用时换项目抛 409
     */
    void update(Long id, ExamSubjectSaveDTO dto);

    /**
     * 删除科目（逻辑删除）。
     *
     * <p>被有效年度科目引用时拒绝，不做静默级联删除 ——
     * 删掉科目会让年度科目指向一个不存在的记录。</p>
     *
     * @param id 科目ID
     * @throws com.certilearn.common.exception.BizException
     *         id 非法抛 400；科目不存在抛 404；被引用抛 409
     */
    void delete(Long id);
}
