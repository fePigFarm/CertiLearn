package com.certilearn.exam.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.certilearn.common.audit.UserNameResolver;
import com.certilearn.common.exception.BizException;
import com.certilearn.common.logging.OperationLog;
import com.certilearn.common.result.PageResult;
import com.certilearn.common.result.ResultCode;
import com.certilearn.exam.converter.admin.ExamYearSubjectAdminConverter;
import com.certilearn.exam.dto.ExamYearSubjectQuery;
import com.certilearn.exam.dto.ExamYearSubjectSaveDTO;
import com.certilearn.exam.entity.ExamProjectYear;
import com.certilearn.exam.entity.ExamSubject;
import com.certilearn.exam.entity.ExamYearSubject;
import com.certilearn.exam.enums.DisplayStatus;
import com.certilearn.exam.mapper.ExamProjectYearMapper;
import com.certilearn.exam.mapper.ExamSubjectMapper;
import com.certilearn.exam.mapper.ExamYearSubjectMapper;
import com.certilearn.exam.mapper.result.ExamYearSubjectWithDetail;
import com.certilearn.exam.service.ExamYearSubjectService;
import com.certilearn.exam.vo.admin.ExamYearSubjectAdminVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Objects;

/**
 * 年度科目业务实现。
 *
 * <h3>本模块最核心的一条规则：年度和科目必须属于同一项目</h3>
 * <p>为什么必须校验：年度属于项目 A，科目属于项目 B，两者挂在一起后，</p>
 *
 * <pre>
 * 项目A · 2026 年度
 *   └── 年度科目：审计                ← 这是项目B（注册会计师）的科目
 * </pre>
 *
 * <p>后果不只是"看起来怪"：课程版本后来要关联年度科目（{@code teaching_course_version_subject}），
 * 于是「一级建造师 2026」的课程里会出现注册会计师的内容。学员买错课，
 * 这是钱的问题。</p>
 *
 * <h3>为什么数据库拦不住</h3>
 * <p>没有物理外键，也无法用一条 CHECK 表达「跨两张表比较 project_id」。
 * 只能由应用层查两次再比对。</p>
 */
@Service
public class ExamYearSubjectServiceImpl implements ExamYearSubjectService {

    private static final Logger log = LoggerFactory.getLogger(ExamYearSubjectServiceImpl.class);

    private final ExamYearSubjectMapper examYearSubjectMapper;
    private final ExamProjectYearMapper examProjectYearMapper;
    private final ExamSubjectMapper examSubjectMapper;
    private final UserNameResolver userNameResolver;

    public ExamYearSubjectServiceImpl(ExamYearSubjectMapper examYearSubjectMapper,
                                     ExamProjectYearMapper examProjectYearMapper,
                                     ExamSubjectMapper examSubjectMapper,
                                 UserNameResolver userNameResolver) {
        this.examYearSubjectMapper = examYearSubjectMapper;
        this.examProjectYearMapper = examProjectYearMapper;
        this.examSubjectMapper = examSubjectMapper;
        this.userNameResolver = userNameResolver;
    }

    // =====================================================================
    // 查询
    // =====================================================================

    /**
     * 分页查询，走一次四表联查。
     *
     * <p>SQL 只有 2 条（COUNT + 取数），因为项目名/年度/科目名都在同一条 SQL 里
     * 通过 JOIN 拿到了，不需要再补查。</p>
     */
    @Override
    public PageResult<ExamYearSubjectAdminVO> page(ExamYearSubjectQuery query) {
        ExamYearSubjectQuery criteria = query == null ? new ExamYearSubjectQuery() : query;
        criteria.setStatus(normalizeFilter(criteria.getStatus()));
        if (criteria.getStatus() != null) {
            checkStatusValue(criteria.getStatus());
        }
        if (criteria.getKeyword() != null) {
            criteria.setKeyword(criteria.getKeyword().trim());
        }

        IPage<ExamYearSubjectWithDetail> page = examYearSubjectMapper.selectPageWithDetail(
                new Page<>(criteria.getPageNum(), criteria.getPageSize()), criteria);

        PageResult<ExamYearSubjectAdminVO> result = PageResult.of(page, ExamYearSubjectAdminConverter::toVO);
        userNameResolver.fill(result.getList(),
                ExamYearSubjectAdminVO::getCreatedBy, ExamYearSubjectAdminVO::setCreatedByName,
                ExamYearSubjectAdminVO::getUpdatedBy, ExamYearSubjectAdminVO::setUpdatedByName);
        return result;
    }

    @Override
    public ExamYearSubjectAdminVO detail(Long id) {
        if (id == null || id <= 0) {
            throw new BizException(ResultCode.BAD_REQUEST, "年度科目ID必须大于 0");
        }
        ExamYearSubjectWithDetail row = examYearSubjectMapper.selectDetailById(id);
        if (row == null) {
            throw new BizException(ResultCode.NOT_FOUND, "年度科目不存在");
        }
        ExamYearSubjectAdminVO vo = ExamYearSubjectAdminConverter.toVO(row);
        userNameResolver.fill(List.of(vo),
                ExamYearSubjectAdminVO::getCreatedBy, ExamYearSubjectAdminVO::setCreatedByName,
                ExamYearSubjectAdminVO::getUpdatedBy, ExamYearSubjectAdminVO::setUpdatedByName);
        return vo;
    }

    // =====================================================================
    // 写操作
    // =====================================================================

    /**
     * 添加科目到某年度。
     *
     * <p>校验顺序按"代价从低到高"：状态值（纯内存）→ 年度存在（查库）→
     * 科目存在（查库）→ 同项目（内存比较）→ 不重复（查库）。</p>
     */
    @Override
    @OperationLog(module = "exam", operation = "新增年度科目",
            type = OperationLog.OperationType.CREATE, targetType = "exam_year_subject")
    public Long create(ExamYearSubjectSaveDTO dto) {
        checkStatusValue(dto.getStatus());

        ExamProjectYear year = requireYear(dto.getProjectYearId());
        ExamSubject subject = requireSubject(dto.getSubjectId());
        checkSameProject(year, subject);
        checkNotDuplicated(dto.getProjectYearId(), dto.getSubjectId(), null);

        ExamYearSubject entity = ExamYearSubjectAdminConverter.toEntity(dto);
        // 新增不接受外部指定的 id，一律由 MP 的 ASSIGN_ID 生成
        entity.setId(null);

        examYearSubjectMapper.insert(entity);
        log.info("新增年度科目 yearId={} subjectId={} id={}",
                entity.getProjectYearId(), entity.getSubjectId(), entity.getId());
        return entity.getId();
    }

    /**
     * 修改。
     *
     * <p>用 {@code FOR UPDATE} 锁住原记录，理由同年度、科目模块：
     * 「检查是否被专业引用」「检查是否同项目」「检查是否重复」这三件事
     * 到「真正写入」之间存在时间窗口，窗口内被插队会写出错乱数据。</p>
     *
     * <p>注意：即使只改 {@code nameSnapshot} 也会走完整校验 —— 代码简单，
     * 且这三条校验都很便宜（都是主键或索引查询）。</p>
     */
    @Override
    @OperationLog(module = "exam", operation = "修改年度科目",
            type = OperationLog.OperationType.UPDATE, targetType = "exam_year_subject")
    @Transactional
    public void update(Long id, ExamYearSubjectSaveDTO dto) {
        requireActiveForUpdate(id);
        checkStatusValue(dto.getStatus());

        // 专业方向只能挂在专业科目下（见 ExamSpecialtyServiceImpl）。
        // 把分类改成公共科目时，如果下面已经挂了专业，那些专业会变成孤儿数据 ——
        // 它们指向一个"公共科目"，而公共科目按业务定义不该有专业方向。
        // 这条校验与 delete() 里的 existsActiveSpecialty 互为镜像：
        // 删除被专业引用的科目要拒绝，改掉它的专业资格同样要拒绝。
        if (Boolean.FALSE.equals(dto.getIsSpecialty())
                && examYearSubjectMapper.existsActiveSpecialty(id)) {
            throw new BizException(ResultCode.CONFLICT,
                    "该年度科目下已有专业方向，无法改为公共科目");
        }

        ExamProjectYear year = requireYear(dto.getProjectYearId());
        ExamSubject subject = requireSubject(dto.getSubjectId());
        checkSameProject(year, subject);
        checkNotDuplicated(dto.getProjectYearId(), dto.getSubjectId(), id);

        ExamYearSubject entity = ExamYearSubjectAdminConverter.toEntity(dto);
        entity.setId(id);

        int rows = examYearSubjectMapper.updateById(entity);
        if (rows == 0) {
            // 已持有行锁，正常不会走到；保留作为兜底
            throw new BizException(ResultCode.NOT_FOUND, "年度科目不存在或已被删除");
        }
        log.info("修改年度科目 id={} yearId={} subjectId={}",
                id, entity.getProjectYearId(), entity.getSubjectId());
    }

    /**
     * 从年度中移除科目（逻辑删除）。
     *
     * <p>被专业引用时拒绝。专业（{@code exam_specialty}）通过
     * {@code year_subject_id} 从属于年度科目，直接删会留下指向不存在记录的孤儿子行。</p>
     */
    @Override
    @OperationLog(module = "exam", operation = "删除年度科目",
            type = OperationLog.OperationType.DELETE, targetType = "exam_year_subject")
    @Transactional
    public void delete(Long id) {
        requireActiveForUpdate(id);
        if (examYearSubjectMapper.existsActiveSpecialty(id)) {
            throw new BizException(ResultCode.CONFLICT, "该年度科目下已有专业方向，无法删除");
        }

        int rows = examYearSubjectMapper.deleteById(id);
        if (rows == 0) {
            throw new BizException(ResultCode.NOT_FOUND, "年度科目不存在或已被删除");
        }
        log.info("删除年度科目 id={}", id);
    }

    // =====================================================================
    // 私有校验
    // =====================================================================

    /**
     * 按主键取并加行锁，不存在抛 404。
     *
     * <p>必须在 {@code @Transactional} 方法内调用，否则锁随语句立即释放。</p>
     */
    private void requireActiveForUpdate(Long id) {
        if (id == null || id <= 0) {
            throw new BizException(ResultCode.BAD_REQUEST, "年度科目ID必须大于 0");
        }
        if (examYearSubjectMapper.selectActiveForUpdate(id) == null) {
            throw new BizException(ResultCode.NOT_FOUND, "年度科目不存在");
        }
    }

    /** 取出年度，不存在抛 404。{@code selectById} 自动过滤逻辑删除 */
    private ExamProjectYear requireYear(Long projectYearId) {
        if (projectYearId == null || projectYearId <= 0) {
            throw new BizException(ResultCode.BAD_REQUEST, "年度ID必须大于 0");
        }
        ExamProjectYear year = examProjectYearMapper.selectById(projectYearId);
        if (year == null) {
            throw new BizException(ResultCode.NOT_FOUND, "项目考试年度不存在");
        }
        return year;
    }

    /** 取出科目，不存在抛 404 */
    private ExamSubject requireSubject(Long subjectId) {
        if (subjectId == null || subjectId <= 0) {
            throw new BizException(ResultCode.BAD_REQUEST, "科目ID必须大于 0");
        }
        ExamSubject subject = examSubjectMapper.selectById(subjectId);
        if (subject == null) {
            throw new BizException(ResultCode.NOT_FOUND, "考试科目不存在");
        }
        return subject;
    }

    /**
     * 校验年度和科目属于同一项目。
     *
     * <p>这是本模块最关键的一条，且<b>数据库无法表达</b> ——
     * 要比较的是两张表的 {@code project_id}，没有外键约束能覆盖这种跨表相等性。</p>
     *
     * <p>为什么用 409 而不是 400：请求格式没问题，是两个合法资源之间的
     * 业务关系不成立，属于「冲突」而非「参数错误」。</p>
     */
    private void checkSameProject(ExamProjectYear year, ExamSubject subject) {
        if (!Objects.equals(year.getProjectId(), subject.getProjectId())) {
            throw new BizException(ResultCode.CONFLICT,
                    "年度和考试科目须属于同一项目");
        }
    }

    /**
     * 校验同一年度下没有重复挂这门课。
     *
     * <p>对应唯一索引 {@code uk_year_subject(project_year_id, subject_id, active_unique)}。
     * 应用层预检负责友好提示；并发绕过预检时由数据库索引兜底，
     * 抛 {@code DuplicateKeyException} 经全局处理器转成 409。</p>
     *
     * @param excludeId 修改场景传自身 id（否则「只改名字不改关联」会误判重复）；
     *                  新增场景传 null
     */
    private void checkNotDuplicated(Long projectYearId, Long subjectId, Long excludeId) {
        LambdaQueryWrapper<ExamYearSubject> wrapper = new LambdaQueryWrapper<ExamYearSubject>()
                .eq(ExamYearSubject::getProjectYearId, projectYearId)
                .eq(ExamYearSubject::getSubjectId, subjectId)
                // excludeId 为 null 时不能拼接 ne(id, null)：
                // SQL 里 id <> NULL 恒为 UNKNOWN，一条也查不出来，查重永远通过
                .ne(excludeId != null, ExamYearSubject::getId, excludeId);

        if (examYearSubjectMapper.selectCount(wrapper) > 0) {
            throw new BizException(ResultCode.CONFLICT, "该年度下已存在此科目");
        }
    }

    /** 展示状态取值校验。枚举是唯一真相，不用 @Pattern 抄第二遍取值 */
    private void checkStatusValue(String status) {
        if (!DisplayStatus.isValid(status)) {
            throw new BizException(ResultCode.BAD_REQUEST, "展示状态非法，应为 ENABLED / DISABLED");
        }
    }

    /** 空白字符串统一按「不筛选」处理，避免拼出 status = '' 这种无效条件 */
    private String normalizeFilter(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
