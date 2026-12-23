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
 * <h3>删除保护：唯一需要额外校验的操作</h3>
 * <p>讲师被课程引用时不能删除。检查范围<b>只到第一层</b>（课程），
 * 不递归检查课程版本、章节、课时：</p>
 *
 * <pre>
 * 讲师 → 课程 → 课程版本 → 章节 → 课时
 *  ↑ 只查这一层
 * </pre>
 *
 * <p>理由：课程自己也有删除保护（被课程版本引用时删不掉）。所以第一层
 * 拦住之后，整条链就不可能断。逐层递归检查会产生 N 次跨表查询，
 * 而收益是零。</p>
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
     * @param id  讲师ID
     * @param dto 讲师信息
     * @throws com.certilearn.common.exception.BizException
     *         讲师不存在抛 404，枚举值非法抛 400
     */
    void update(Long id, TeachingTeacherSaveDTO dto);

    /**
     * 删除讲师（逻辑删除）。
     *
     * <p><b>被课程引用时拒绝删除</b>（409）。错误信息里带上课程数量，
     * 让运营知道"还有几门课在用这个讲师"。</p>
     *
     * @param id 讲师ID
     * @throws com.certilearn.common.exception.BizException
     *         讲师不存在抛 404，被课程引用抛 409
     */
    void delete(Long id);
}
