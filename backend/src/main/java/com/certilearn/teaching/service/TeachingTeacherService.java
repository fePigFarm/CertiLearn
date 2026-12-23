package com.certilearn.teaching.service;

import com.certilearn.common.result.PageResult;
import com.certilearn.teaching.dto.TeachingTeacherQuery;
import com.certilearn.teaching.dto.TeachingTeacherSaveDTO;
import com.certilearn.teaching.vo.admin.TeachingTeacherAdminVO;

/**
 * 讲师管理服务。
 *
 * <h3>讲师是教学体系的起点</h3>
 * <p>它没有上游依赖，是唯一可以"从零开始建数据"的表。后续的课程、课程版本、
 * 章节、课时都要直接或间接引用它。</p>
 *
 * <h3>没有删除，只有上线 / 下线</h3>
 * <p>讲师不提供删除能力，下线通过 {@code status = DISABLED} 实现。理由：</p>
 * <ul>
 *   <li><b>历史可追溯</b>：三年前的课程是谁讲的，删了讲师就查不到</li>
 *   <li><b>被引用概率高</b>：讲师是业务链起点，几乎被所有课程引用</li>
 *   <li><b>行业惯例</b>：师资数据应归档而非删除</li>
 * </ul>
 *
 * <p>表里的 {@code deleted} 字段保留给极端情况下的 DBA 操作，
 * 不通过接口暴露。</p>
 */
public interface TeachingTeacherService {

    /**
     * 分页查询讲师列表。
     *
     * <p>每条记录附带 {@code courseCount}：被多少课程引用。这个数字让运营
     * 在删除前能判断影响范围，不必"点删除试一下"。</p>
     *
     * @param query 查询条件
     * @return 分页结果
     */
    PageResult<TeachingTeacherAdminVO> page(TeachingTeacherQuery query);

    /**
     * 查询讲师详情。
     *
     * @param id 讲师ID
     * @return 讲师详情，含 {@code courseCount}
     * @throws com.certilearn.common.exception.BizException 讲师不存在时抛 404
     */
    TeachingTeacherAdminVO detail(Long id);

    /**
     * 新增讲师。
     *
     * <p>校验：合作类型合法、状态合法。姓名<b>不查重</b>——现实中会有同名讲师。</p>
     *
     * @param dto 讲师信息
     * @return 新建讲师的ID
     * @throws com.certilearn.common.exception.BizException 枚举值非法时抛 400
     */
    Long create(TeachingTeacherSaveDTO dto);

    /**
     * 修改讲师。
     *
     * <p>以路径 {@code id} 为准，请求体里的 id 被忽略。</p>
     *
     * <p><b>本接口同时承担"上线 / 下线"</b>：把 {@code status} 改成
     * {@code DISABLED} 即为下线。不单独提供开关接口，因为：</p>
     * <ul>
     *   <li>下线只是改一个字段，和"改简介"没有本质区别</li>
     *   <li>单独一个接口会让权限码分裂（改状态要不要单独授权？）</li>
     * </ul>
     *
     * @param id  讲师ID
     * @param dto 讲师信息
     * @throws com.certilearn.common.exception.BizException
     *         讲师不存在抛 404，枚举值非法抛 400
     */
    void update(Long id, TeachingTeacherSaveDTO dto);
}
