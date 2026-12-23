package com.certilearn.teaching.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.certilearn.common.audit.UserNameResolver;
import com.certilearn.common.exception.BizException;
import com.certilearn.common.logging.OperationLog;
import com.certilearn.common.result.PageResult;
import com.certilearn.common.result.ResultCode;
import com.certilearn.teaching.converter.admin.TeachingTeacherAdminConverter;
import com.certilearn.teaching.dto.TeachingTeacherQuery;
import com.certilearn.teaching.dto.TeachingTeacherSaveDTO;
import com.certilearn.teaching.entity.TeachingTeacher;
import com.certilearn.teaching.enums.CooperationType;
import com.certilearn.teaching.enums.TeachingStatus;
import com.certilearn.teaching.mapper.TeachingTeacherMapper;
import com.certilearn.teaching.service.TeachingTeacherService;
import com.certilearn.teaching.vo.admin.TeachingTeacherAdminVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 讲师业务实现。
 *
 * <h3>本模块唯一的业务规则：删除前检查课程引用</h3>
 * <p>其余都是标准 CRUD。相比前面的模块，这里少了两个复杂度：</p>
 *
 * <table border="1">
 *   <tr><th>其他模块有、本模块没有</th><th>原因</th></tr>
 *   <tr><td>编码唯一性校验</td><td>讲师没有 code 字段，姓名不要求唯一</td></tr>
 *   <tr><td>父级存在性校验</td><td>讲师是业务链起点，没有上游</td></tr>
 *   <tr><td>行锁（{@code FOR UPDATE}）</td><td>没有"校验通过但写入前被插队"的竞态场景</td></tr>
 * </table>
 *
 * <h3>为什么没有行锁</h3>
 * <p>其他模块加锁是因为"父级存在性 + 编码唯一"这两个判断到写入之间存在窗口。
 * 本模块既不查父级也没有唯一约束，写入就是单纯的一条 INSERT/UPDATE，
 * 数据库本身就能保证原子性，不需要额外加锁。</p>
 */
@Service
public class TeachingTeacherServiceImpl implements TeachingTeacherService {

    private static final Logger log = LoggerFactory.getLogger(TeachingTeacherServiceImpl.class);

    private final TeachingTeacherMapper teacherMapper;
    private final UserNameResolver userNameResolver;

    public TeachingTeacherServiceImpl(TeachingTeacherMapper teacherMapper,
                                      UserNameResolver userNameResolver) {
        this.teacherMapper = teacherMapper;
        this.userNameResolver = userNameResolver;
    }

    // =====================================================================
    // 查询
    // =====================================================================

    /**
     * 分页查询讲师。
     *
     * <p>总共两次数据库往返：</p>
     * <ol>
     *   <li>分页查讲师（COUNT + 取数，由 MP 分页插件完成）</li>
     *   <li>批量统计当前页的课程数（一条 GROUP BY）</li>
     * </ol>
     *
     * <p>姓名解析（{@code createdByName}）走 {@link UserNameResolver}，
     * 内部也是一条批量查询，不产生 N+1。</p>
     */
    @Override
    public PageResult<TeachingTeacherAdminVO> page(TeachingTeacherQuery query) {
        TeachingTeacherQuery criteria = query == null ? new TeachingTeacherQuery() : query;

        LambdaQueryWrapper<TeachingTeacher> wrapper = new LambdaQueryWrapper<>();

        // 关键字：姓名或擅长领域模糊匹配。
        // 必须用 and(...) 包住：不加括号时 AND 优先级高于 OR，
        // 条件会变成「(其他条件 AND 姓名匹配) OR 擅长领域匹配」，
        // 擅长领域匹配那条会绕过所有筛选
        if (StringUtils.hasText(criteria.getKeyword())) {
            String kw = criteria.getKeyword().trim();
            wrapper.and(w -> w.like(TeachingTeacher::getName, kw)
                    .or()
                    .like(TeachingTeacher::getExpertise, kw));
        }

        if (StringUtils.hasText(criteria.getCooperationType())) {
            wrapper.eq(TeachingTeacher::getCooperationType, criteria.getCooperationType().trim());
        }

        if (StringUtils.hasText(criteria.getStatus())) {
            wrapper.eq(TeachingTeacher::getStatus, criteria.getStatus().trim());
        }

        // 按 ID 升序。加第二排序字段保证结果稳定：
        // 只按一个字段排序时，值相同的记录在翻页时可能重复或遗漏
        wrapper.orderByAsc(TeachingTeacher::getId);

        Page<TeachingTeacher> page = teacherMapper.selectPage(
                new Page<>(criteria.getPageNum(), criteria.getPageSize()), wrapper);

        List<TeachingTeacherAdminVO> vos = toVOsWithCourseCount(page.getRecords());

        return PageResult.of(vos, page.getTotal(), criteria.getPageNum(), criteria.getPageSize());
    }

    @Override
    public TeachingTeacherAdminVO detail(Long id) {
        TeachingTeacher entity = teacherMapper.selectById(id);
        if (entity == null) {
            throw new BizException(ResultCode.NOT_FOUND, "讲师不存在");
        }
        TeachingTeacherAdminVO vo = TeachingTeacherAdminConverter.toVO(entity);
        // 详情只有一条，用单个统计即可，不需要批量
        vo.setCourseCount(teacherMapper.countCoursesByTeacherId(id));
        userNameResolver.fill(List.of(vo),
                TeachingTeacherAdminVO::getCreatedBy, TeachingTeacherAdminVO::setCreatedByName,
                TeachingTeacherAdminVO::getUpdatedBy, TeachingTeacherAdminVO::setUpdatedByName);
        return vo;
    }

    // =====================================================================
    // 写操作
    // =====================================================================

    @Override
    @OperationLog(module = "teaching", operation = "新增讲师",
            type = OperationLog.OperationType.CREATE, targetType = "teaching_teacher")
    public Long create(TeachingTeacherSaveDTO dto) {
        // 校验顺序按"代价从低到高"：枚举值（纯内存）→ 写库
        checkCooperationType(dto.getCooperationType());
        checkStatusValue(dto.getStatus());

        TeachingTeacher entity = TeachingTeacherAdminConverter.toEntity(dto);
        // 新增不接受外部指定的 id，一律由 MP 的 ASSIGN_ID 生成
        entity.setId(null);

        teacherMapper.insert(entity);
        log.info("新增讲师 name={} type={} id={}",
                entity.getName(), entity.getCooperationType(), entity.getId());
        return entity.getId();
    }

    @Override
    @OperationLog(module = "teaching", operation = "修改讲师",
            type = OperationLog.OperationType.UPDATE, targetType = "teaching_teacher")
    @Transactional
    public void update(Long id, TeachingTeacherSaveDTO dto) {
        requireExisting(id);
        checkCooperationType(dto.getCooperationType());
        checkStatusValue(dto.getStatus());

        TeachingTeacher entity = TeachingTeacherAdminConverter.toEntity(dto);
        entity.setId(id);

        int rows = teacherMapper.updateById(entity);
        if (rows == 0) {
            // 查询与更新之间被删。保留兜底，不静默失败
            throw new BizException(ResultCode.NOT_FOUND, "讲师不存在或已被删除");
        }
        log.info("修改讲师 id={} name={}", id, entity.getName());
    }

    /**
     * 删除讲师（逻辑删除）。
     *
     * <h3>为什么要检查课程引用</h3>
     * <p>讲师是业务链的源头。如果课程还在用这个讲师，删掉会让课程指向一个
     * 不存在的讲师——列表里显示空白，详情页报错，而运营不知道发生了什么。</p>
     *
     * <h3>为什么错误信息要带课程数量</h3>
     * <p>只说"被引用，不能删除"，运营还得自己去查是哪几门课。
     * 带上数字至少能判断工作量：1 门课 vs 20 门课，处理方式完全不同。</p>
     */
    @Override
    @OperationLog(module = "teaching", operation = "删除讲师",
            type = OperationLog.OperationType.DELETE, targetType = "teaching_teacher")
    public void delete(Long id) {
        requireExisting(id);

        long courseCount = teacherMapper.countCoursesByTeacherId(id);
        if (courseCount > 0) {
            throw new BizException(ResultCode.CONFLICT,
                    "该讲师已被 " + courseCount + " 门课程引用，无法删除");
        }

        int rows = teacherMapper.deleteById(id);
        if (rows == 0) {
            throw new BizException(ResultCode.NOT_FOUND, "讲师不存在或已被删除");
        }
        log.info("删除讲师 id={}", id);
    }

    // =====================================================================
    // 私有方法
    // =====================================================================

    /**
     * 把实体列表转成 VO 列表，并批量填充 {@code courseCount}。
     *
     * <h3>为什么不能逐条查</h3>
     * <p>一页 10 条讲师就是 10 次数据库往返。虽然单次很快，但网络往返
     * 的固定开销（即使本地也有序列化和 TCP）会累积成明显延迟。
     * 一条 {@code GROUP BY} 就能拿到全部。</p>
     *
     * <h3>为什么没有课程引用的讲师要单独兜底</h3>
     * <p>{@code GROUP BY} 只返回"有数据"的分组。没有课程的讲师不会出现在
     * 结果集里，如果直接用 {@code map.get(id)} 会得到 null，
     * 前端显示为空白而不是 0。</p>
     */
    private List<TeachingTeacherAdminVO> toVOsWithCourseCount(List<TeachingTeacher> entities) {
        if (entities.isEmpty()) {
            return List.of();
        }

        List<Long> ids = entities.stream().map(TeachingTeacher::getId).toList();

        // 一条 SQL 查出当前页所有讲师的课程数，避免 N+1
        Map<Long, Long> countMap = teacherMapper.countCoursesByTeacherIds(ids).stream()
                .collect(Collectors.toMap(
                        TeachingTeacherMapper.TeacherCourseCount::teacherId,
                        TeachingTeacherMapper.TeacherCourseCount::courseCount));

        List<TeachingTeacherAdminVO> vos = entities.stream()
                .map(TeachingTeacherAdminConverter::toVO)
                .toList();

        for (TeachingTeacherAdminVO vo : vos) {
            // 没有课程引用的讲师不在 countMap 里，兜底为 0
            vo.setCourseCount(countMap.getOrDefault(vo.getId(), 0L));
        }

        userNameResolver.fill(vos,
                TeachingTeacherAdminVO::getCreatedBy, TeachingTeacherAdminVO::setCreatedByName,
                TeachingTeacherAdminVO::getUpdatedBy, TeachingTeacherAdminVO::setUpdatedByName);
        return vos;
    }

    /**
     * 校验合作类型取值。
     *
     * <p>用枚举做唯一真相，不在 DTO 上抄 {@code @Pattern}。</p>
     */
    private void checkCooperationType(String cooperationType) {
        if (!CooperationType.isValid(cooperationType)) {
            throw new BizException(ResultCode.BAD_REQUEST,
                    "合作类型非法，应为 INTERNAL / EXTERNAL");
        }
    }

    /** 校验状态取值 */
    private void checkStatusValue(String status) {
        if (!TeachingStatus.isValid(status)) {
            throw new BizException(ResultCode.BAD_REQUEST, "状态非法，应为 ENABLED / DISABLED");
        }
    }

    /** 按主键取，不存在抛 404 */
    private void requireExisting(Long id) {
        if (id == null || id <= 0) {
            throw new BizException(ResultCode.BAD_REQUEST, "讲师ID必须大于 0");
        }
        if (teacherMapper.selectById(id) == null) {
            throw new BizException(ResultCode.NOT_FOUND, "讲师不存在");
        }
    }
}
