package com.certilearn.exam.service;

import com.certilearn.common.result.PageResult;
import com.certilearn.exam.dto.ExamProjectQuery;
import com.certilearn.exam.dto.ExamProjectSaveDTO;
import com.certilearn.exam.vo.admin.ExamProjectAdminVO;

/**
 * 考试项目业务服务。
 *
 * <h3>为什么 Service 不按 API 面拆分（而 VO 拆了）</h3>
 * <p>VO 是<b>接口契约</b>，必须按 API 面隔离，否则管理端字段会泄露到学员端。而 Service 承载的是
 * <b>业务规则</b>，规则本身是跨端共享的——「项目名不能为空」对后台和学员端是同一条规则。
 * 等到学员端真正出现<b>不同规则</b>时（例如「学员端只能看到 ENABLED 的项目」），再拆不迟。</p>
 *
 * <p>当前方法返回 {@code ExamProjectAdminVO}，是因为管理端是 V1.0 唯一已建设的 API 面。
 * 学员端接入时，会新增返回 {@code ExamProjectPortalVO} 的方法，届时评估是否拆分 Service。</p>
 *
 * <h3>为什么用接口 + 实现</h3>
 * <ul>
 *   <li>符合多数 Java 团队的规范，便于将来协作者阅读</li>
 *   <li>Spring 的 {@code @Transactional}、AOP 代理在某些场景下依赖接口</li>
 *   <li>测试时便于 mock（例如只测 Controller 时 mock 掉 Service）</li>
 * </ul>
 *
 * <h3>职责边界</h3>
 * <p>本层做三件事：<b>业务校验</b>、<b>编排</b>（调 Mapper + Converter）、<b>决定事务边界</b>。
 * 不做的事：接收 HTTP 请求（Controller）、拼 SQL（Mapper）、改字段可见性（Converter）。</p>
 */
public interface ExamProjectService {

    /**
     * 分页查询考试项目列表。
     *
     * @param query 查询条件，分页参数已含默认值
     * @return 分页结果，{@code list} 中元素为管理端视图对象
     */
    PageResult<ExamProjectAdminVO> page(ExamProjectQuery query);

    /**
     * 按主键查询详情。
     *
     * @param id 项目ID
     * @return 管理端视图对象
     * @throws com.certilearn.common.exception.BizException 项目不存在时抛出，错误码 404
     */
    ExamProjectAdminVO detail(Long id);

    /**
     * 新建考试项目。
     *
     * @param dto 请求参数，其 {@code id} 应为 null
     * @return 新建项目的ID（雪花算法生成）
     * @throws com.certilearn.common.exception.BizException 项目编码已存在时抛出，错误码 409
     */
    Long create(ExamProjectSaveDTO dto);

    /**
     * 修改考试项目。
     *
     * @param id  项目ID（以路径参数为准，会覆盖 DTO 中的 id）
     * @param dto 请求参数
     * @throws com.certilearn.common.exception.BizException 项目不存在时抛 404；编码与他人重复时抛 409
     */
    void update(Long id, ExamProjectSaveDTO dto);

    /**
     * 逻辑删除考试项目。
     *
     * <p>{@code deleteById} 会被 MyBatis-Plus 改写为
     * {@code UPDATE exam_project SET deleted = 1 WHERE id = ? AND deleted = 0}，
     * 数据仍留在表中，所有查询会自动过滤掉。</p>
     *
     * @param id 项目ID
     * @throws com.certilearn.common.exception.BizException 项目不存在时抛出，错误码 404
     */
    void delete(Long id);
}
