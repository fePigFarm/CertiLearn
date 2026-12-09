package com.certilearn.exam.service;

import com.certilearn.common.result.PageResult;
import com.certilearn.exam.dto.ExamProjectYearQuery;
import com.certilearn.exam.dto.ExamProjectYearSaveDTO;
import com.certilearn.exam.vo.admin.ExamProjectYearAdminVO;

/**
 * 项目考试年度业务服务。
 *
 * <h3>为什么方法签名里没有 {@code projectId} 参数（与上一版不同）</h3>
 * <p>上一版把年度当成「项目详情页下的子区域」，所以 <b>每个方法都强制带 projectId</b>，
 * 并靠「参数必须提供」来保证归属。</p>
 *
 * <p>但原型 T03 是一个<b>平铺列表</b>：表格有所属项目列、表单能选项目、支持跨项目搜索。
 * 在这种形态下，{@code projectId} 只是一个<b>普通查询条件</b>（可以为空），
 * 不再是身份标识。所以它归入 {@link ExamProjectYearQuery}，而不是方法签名。</p>
 *
 * <h3>那归属安全怎么办</h3>
 * <p>靠<b>校验</b>而不是靠<b>签名约束</b>：</p>
 * <ul>
 *   <li>新建/修改时，校验 {@code dto.projectId} 对应的项目存在（{@code requireProject}）</li>
 *   <li>未来接入登录后，再加一层「当前用户是否有权操作该项目」的数据权限校验</li>
 * </ul>
 *
 * <p>参数放在 URL 还是请求体都不是安全机制，用户不能直接修改服务端 Java 方法签名。
 * 归属存在校验也不代替用户权限校验。</p>
 */
public interface ExamProjectYearService {

    /**
     * 分页查询年度列表（平铺，跨项目）。
     *
     * <p>支持按所属项目、项目名关键字、考试年度、报名状态、展示状态筛选。</p>
     *
     * @param query 查询条件与分页参数
     * @return 分页结果
     */
    PageResult<ExamProjectYearAdminVO> page(ExamProjectYearQuery query);

    /**
     * 查询单个年度的详情。
     *
     * @param id 年度ID
     * @return 年度详情，含所属项目名
     * @throws com.certilearn.common.exception.BizException 年度不存在时抛 404
     */
    ExamProjectYearAdminVO detail(Long id);

    /**
     * 新建年度。
     *
     * @param dto 年度信息，{@code projectId} 必填
     * @return 新建年度的ID
     * @throws com.certilearn.common.exception.BizException
     *         项目不存在抛 404；同项目下该年度已存在抛 409；状态值非法抛 400
     */
    Long create(ExamProjectYearSaveDTO dto);

    /**
     * 修改年度。
     *
     * <p>允许变更所属项目，但存在有效年度科目时禁止更换。
     * 必填字段须完整提交；description 为 null 或省略时清空。</p>
     *
     * @param id  年度ID
     * @param dto 年度信息
     * @throws com.certilearn.common.exception.BizException
     *         年度或目标项目不存在抛 404；改成已存在的年度抛 409
     */
    void update(Long id, ExamProjectYearSaveDTO dto);

    /**
     * 删除年度（逻辑删除）。存在有效年度科目时拒绝；删除后允许创建同项目同年份的新记录。
     *
     * @param id 年度ID
     * @throws com.certilearn.common.exception.BizException 年度不存在时抛 404
     */
    void delete(Long id);
}
