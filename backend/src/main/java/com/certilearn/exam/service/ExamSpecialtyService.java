package com.certilearn.exam.service;

import com.certilearn.common.result.PageResult;
import com.certilearn.exam.dto.ExamSpecialtyQuery;
import com.certilearn.exam.dto.ExamSpecialtySaveDTO;
import com.certilearn.exam.vo.admin.ExamSpecialtyAdminVO;

/**
 * 专业方向业务服务（管理端，原型 T06）。
 *
 * <h3>它在业务链的末端</h3>
 * <pre>
 * 项目 → 年度 → 年度科目（必须是专业科目）→ 专业方向
 *                                              ↑ 到这里结束
 * </pre>
 *
 * <p>课程版本关联的是「年度科目」，不是专业。所以专业是<b>叶子节点</b>，
 * 没有下游业务表引用它 —— 删除时不需要做引用保护。</p>
 *
 * <h3>本模块唯一的硬规则：只能挂在专业科目下</h3>
 * <p>公共科目（建设工程经济、法规）所有考生都要考，不存在「选哪个方向」。
 * 如果把专业挂到公共课上，会出现「建设工程经济 · 建筑工程」这种荒谬组合。</p>
 *
 * <p>这条规则数据库表达不了（要跨表读 {@code exam_year_subject.is_specialty}），
 * 必须由 Service 校验。</p>
 *
 * <h3>为什么修改时也要重查父级</h3>
 * <p>如果允许把专业的 {@code yearSubjectId} 从专业科目改到公共科目，
 * 同样会产生脏数据。所以改父级时要重新校验，不能只在新增时校验。</p>
 */
public interface ExamSpecialtyService {

    /**
     * 分页查询专业列表（平铺，可按年度科目下钻）。
     *
     * <p>返回的 VO 已包含所属年度科目名、项目名与考试年度 —— 由一次联查取回，
     * 不会产生 N+1。</p>
     *
     * @param query 查询条件与分页参数
     * @return 分页结果
     * @throws com.certilearn.common.exception.BizException 状态取值非法时抛 400
     */
    PageResult<ExamSpecialtyAdminVO> page(ExamSpecialtyQuery query);

    /**
     * 查询单个专业的详情。
     *
     * @param id 专业ID
     * @return 详情，含父级科目、项目、年度
     * @throws com.certilearn.common.exception.BizException
     *         id 非法抛 400；记录不存在抛 404
     */
    ExamSpecialtyAdminVO detail(Long id);

    /**
     * 在某个专业科目下添加专业方向。
     *
     * @param dto 专业信息
     * @return 新建记录的ID
     * @throws com.certilearn.common.exception.BizException
     *         状态值非法抛 400；年度科目不存在抛 404；
     *         父级不是专业科目抛 409；同科目下编码重复抛 409
     */
    Long create(ExamSpecialtySaveDTO dto);

    /**
     * 修改专业。
     *
     * <p>若改变了 {@code yearSubjectId}，会重新校验父级是否为专业科目。</p>
     *
     * @param id  专业ID（以路径参数为准）
     * @param dto 专业信息
     * @throws com.certilearn.common.exception.BizException
     *         id 非法抛 400；记录/年度科目不存在抛 404；
     *         父级不是专业科目或编码重复抛 409
     */
    void update(Long id, ExamSpecialtySaveDTO dto);

    /**
     * 删除专业（逻辑删除）。
     *
     * <p>不需要引用检查 —— 专业没有被任何下游表引用。
     * 删除后允许重新添加同编码的专业（唯一索引的 {@code active_unique}
     * 生成列保证已删除的历史不占用组合键）。</p>
     *
     * @param id 专业ID
     * @throws com.certilearn.common.exception.BizException
     *         id 非法抛 400；记录不存在抛 404
     */
    void delete(Long id);
}
