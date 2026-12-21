package com.certilearn.exam.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.certilearn.common.audit.UserNameResolver;
import com.certilearn.common.exception.BizException;
import com.certilearn.common.logging.OperationLog;
import com.certilearn.common.result.PageResult;
import com.certilearn.common.result.ResultCode;
import com.certilearn.exam.converter.admin.ExamSpecialtyAdminConverter;
import com.certilearn.exam.dto.ExamSpecialtyQuery;
import com.certilearn.exam.dto.ExamSpecialtySaveDTO;
import com.certilearn.exam.entity.ExamSpecialty;
import com.certilearn.exam.entity.ExamYearSubject;
import com.certilearn.exam.enums.DisplayStatus;
import com.certilearn.exam.mapper.ExamSpecialtyMapper;
import com.certilearn.exam.mapper.ExamYearSubjectMapper;
import com.certilearn.exam.mapper.result.ExamSpecialtyWithDetail;
import com.certilearn.exam.service.ExamSpecialtyService;
import com.certilearn.exam.vo.admin.ExamSpecialtyAdminVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 专业方向业务实现。
 *
 * <h3>唯一的硬规则：只能挂在专业科目下</h3>
 * <p>这是本模块最重要的校验，也是数据库表达不了的一条：</p>
 *
 * <pre>
 * exam_year_subject.is_specialty = true   → 可以挂专业
 * exam_year_subject.is_specialty = false  → 拒绝
 * </pre>
 *
 * <p><b>为什么必须拦：</b>公共科目（建设工程经济、法规）所有考生都要考，
 * 不存在"选哪个方向"的问题。挂上去会产生「建设工程经济 · 建筑工程」
 * 这种荒谬数据，而且列表里会误导运营。</p>
 *
 * <p>原型 T06 的下拉框也印证了这点 —— 候选列表被过滤成
 * {@code registry().annual.filter(a =&gt; a.type === "专业科目")}。
 * 但前端的过滤只是"方便"，不能当校验 —— 直接调接口就能绕过。</p>
 *
 * <h3>为什么没有引用保护</h3>
 * <p>专业是业务链的叶子：课程版本关联「年度科目」，不关联专业。
 * 没有下游表引用它，所以删除时不需要检查孤儿数据。</p>
 *
 * <p>这与前面几个模块都不同（年度被科目引用、科目被年度科目引用、
 * 年度科目被专业引用），是本模块的一个简化点。</p>
 */
@Service
public class ExamSpecialtyServiceImpl implements ExamSpecialtyService {

    private static final Logger log = LoggerFactory.getLogger(ExamSpecialtyServiceImpl.class);

    private final ExamSpecialtyMapper examSpecialtyMapper;
    private final ExamYearSubjectMapper examYearSubjectMapper;
    private final UserNameResolver userNameResolver;

    public ExamSpecialtyServiceImpl(ExamSpecialtyMapper examSpecialtyMapper,
                                    ExamYearSubjectMapper examYearSubjectMapper,
                                 UserNameResolver userNameResolver) {
        this.examSpecialtyMapper = examSpecialtyMapper;
        this.examYearSubjectMapper = examYearSubjectMapper;
        this.userNameResolver = userNameResolver;
    }

    // =====================================================================
    // 查询
    // =====================================================================

    /**
     * 分页查询，走一次四表联查（专业 → 年度科目 → 年度 → 项目）。
     *
     * <p>SQL 只有 2 条（COUNT + 取数），因为父级信息都在同一条 SQL 里通过
     * JOIN 拿到了，不需要再补查。</p>
     */
    @Override
    public PageResult<ExamSpecialtyAdminVO> page(ExamSpecialtyQuery query) {
        ExamSpecialtyQuery criteria = query == null ? new ExamSpecialtyQuery() : query;
        criteria.setStatus(normalizeFilter(criteria.getStatus()));
        if (criteria.getStatus() != null) {
            checkStatusValue(criteria.getStatus());
        }
        if (criteria.getKeyword() != null) {
            criteria.setKeyword(criteria.getKeyword().trim());
        }

        IPage<ExamSpecialtyWithDetail> page = examSpecialtyMapper.selectPageWithDetail(
                new Page<>(criteria.getPageNum(), criteria.getPageSize()), criteria);

        PageResult<ExamSpecialtyAdminVO> result = PageResult.of(page, ExamSpecialtyAdminConverter::toVO);
        userNameResolver.fill(result.getList(),
                ExamSpecialtyAdminVO::getCreatedBy, ExamSpecialtyAdminVO::setCreatedByName,
                ExamSpecialtyAdminVO::getUpdatedBy, ExamSpecialtyAdminVO::setUpdatedByName);
        return result;
    }

    @Override
    public ExamSpecialtyAdminVO detail(Long id) {
        if (id == null || id <= 0) {
            throw new BizException(ResultCode.BAD_REQUEST, "专业ID必须大于 0");
        }
        ExamSpecialtyWithDetail row = examSpecialtyMapper.selectDetailById(id);
        if (row == null) {
            throw new BizException(ResultCode.NOT_FOUND, "专业不存在");
        }
        ExamSpecialtyAdminVO vo = ExamSpecialtyAdminConverter.toVO(row);
        userNameResolver.fill(List.of(vo),
                ExamSpecialtyAdminVO::getCreatedBy, ExamSpecialtyAdminVO::setCreatedByName,
                ExamSpecialtyAdminVO::getUpdatedBy, ExamSpecialtyAdminVO::setUpdatedByName);
        return vo;
    }

    // =====================================================================
    // 写操作
    // =====================================================================

    /**
     * 新增专业方向。
     *
     * <p>校验顺序按"代价从低到高"：状态值（纯内存）→ 父级存在（查库）→
     * 父级是专业科目（内存判断）→ 编码不重复（查库）。</p>
     */
    @Override
    @OperationLog(module = "exam", operation = "新增专业方向",
            type = OperationLog.OperationType.CREATE, targetType = "exam_specialty")
    public Long create(ExamSpecialtySaveDTO dto) {
        checkStatusValue(dto.getStatus());
        requireSpecialtyYearSubject(dto.getYearSubjectId());
        checkCodeUnique(dto.getYearSubjectId(), dto.getCode(), null);

        ExamSpecialty entity = ExamSpecialtyAdminConverter.toEntity(dto);
        // 新增不接受外部指定的 id，一律由 MP 的 ASSIGN_ID 生成
        entity.setId(null);
        entity.setCode(normalizeCode(entity.getCode()));

        examSpecialtyMapper.insert(entity);
        log.info("新增专业方向 yearSubjectId={} code={} id={}",
                entity.getYearSubjectId(), entity.getCode(), entity.getId());
        return entity.getId();
    }

    /**
     * 修改专业。
     *
     * <p>用 {@code FOR UPDATE} 锁住原记录，理由同前面几个模块：
     * 「父级是否专业科目」「编码是否重复」这两个判断到「真正写入」之间
     * 存在时间窗口，窗口内被插队会写出错乱数据。</p>
     *
     * <p>即使只改名称也会走完整校验 —— 代码简单，且这些校验都是主键/索引查询，很便宜。</p>
     */
    @Override
    @OperationLog(module = "exam", operation = "修改专业方向",
            type = OperationLog.OperationType.UPDATE, targetType = "exam_specialty")
    @Transactional
    public void update(Long id, ExamSpecialtySaveDTO dto) {
        requireActiveForUpdate(id);
        checkStatusValue(dto.getStatus());
        // 改父级时同样要重查：不能把专业从专业课改挂到公共课下
        requireSpecialtyYearSubject(dto.getYearSubjectId());
        checkCodeUnique(dto.getYearSubjectId(), dto.getCode(), id);

        ExamSpecialty entity = ExamSpecialtyAdminConverter.toEntity(dto);
        entity.setId(id);
        entity.setCode(normalizeCode(entity.getCode()));

        int rows = examSpecialtyMapper.updateById(entity);
        if (rows == 0) {
            // 已持有行锁，正常不会走到；保留作为兜底
            throw new BizException(ResultCode.NOT_FOUND, "专业不存在或已被删除");
        }
        log.info("修改专业方向 id={} yearSubjectId={} code={}",
                id, entity.getYearSubjectId(), entity.getCode());
    }

    /**
     * 删除专业（逻辑删除）。
     *
     * <p><b>没有引用检查</b> —— 专业是叶子节点，没有下游表引用它。
     * 这与年度、科目、年度科目三个模块不同。</p>
     *
     * <p>删除后可以重新添加同编码的专业 —— 唯一索引里的 {@code active_unique}
     * 生成列让已删除的历史不占用组合键。</p>
     */
    @Override
    @OperationLog(module = "exam", operation = "删除专业方向",
            type = OperationLog.OperationType.DELETE, targetType = "exam_specialty")
    public void delete(Long id) {
        if (id == null || id <= 0) {
            throw new BizException(ResultCode.BAD_REQUEST, "专业ID必须大于 0");
        }
        int rows = examSpecialtyMapper.deleteById(id);
        if (rows == 0) {
            throw new BizException(ResultCode.NOT_FOUND, "专业不存在或已被删除");
        }
        log.info("删除专业方向 id={}", id);
    }

    // =====================================================================
    // 私有校验
    // =====================================================================

    /**
     * 校验年度科目存在，且<b>是专业科目</b>。
     *
     * <p>这是本模块最核心的一条，数据库无法表达（要跨表读 {@code is_specialty}）。</p>
     *
     * <p>两种失败用不同状态码区分：</p>
     * <ul>
     *   <li>年度科目不存在 → 404（资源找不到）</li>
     *   <li>存在但不是专业科目 → 409（资源都在，关系不成立）</li>
     * </ul>
     *
     * @return 校验通过的年度科目
     */
    private ExamYearSubject requireSpecialtyYearSubject(Long yearSubjectId) {
        if (yearSubjectId == null || yearSubjectId <= 0) {
            throw new BizException(ResultCode.BAD_REQUEST, "年度科目ID必须大于 0");
        }
        ExamYearSubject yearSubject = examYearSubjectMapper.selectById(yearSubjectId);
        if (yearSubject == null) {
            throw new BizException(ResultCode.NOT_FOUND, "年度科目不存在");
        }
        // 注意用 Boolean.TRUE.equals 而不是直接 if(isSpecialty)：
        // 历史数据可能为 null（列是 NOT NULL，但直接改库或其他数据源可能带 null），
        // 直接拆箱会抛 NullPointerException
        if (!Boolean.TRUE.equals(yearSubject.getIsSpecialty())) {
            throw new BizException(ResultCode.CONFLICT,
                    "只有专业科目才能设置专业方向，请检查科目分类");
        }
        return yearSubject;
    }

    /**
     * 按主键取并加行锁，不存在抛 404。
     *
     * <p>必须在 {@code @Transactional} 方法内调用，否则锁随语句立即释放。</p>
     */
    private void requireActiveForUpdate(Long id) {
        if (id == null || id <= 0) {
            throw new BizException(ResultCode.BAD_REQUEST, "专业ID必须大于 0");
        }
        if (examSpecialtyMapper.selectActiveForUpdate(id) == null) {
            throw new BizException(ResultCode.NOT_FOUND, "专业不存在");
        }
    }

    /**
     * 校验同一科目下专业编码唯一。
     *
     * <p>对应唯一索引 {@code uk_subject_code(year_subject_id, code, active_unique)}。
     * <b>条件必须同时包含 yearSubjectId</b>：只按 code 查会把其他科目下的
     * 同编码误判为重复。</p>
     *
     * <p>编码为空时跳过 —— 表上 code 允许 NULL，MySQL 唯一索引允许多个 NULL。</p>
     *
     * @param excludeId 修改场景传自身 id（否则「只改名称不改编码」会误判重复）；
     *                  新增场景传 null
     */
    private void checkCodeUnique(Long yearSubjectId, String code, Long excludeId) {
        if (!StringUtils.hasText(code)) {
            return;
        }
        String normalized = code.trim();
        LambdaQueryWrapper<ExamSpecialty> wrapper = new LambdaQueryWrapper<ExamSpecialty>()
                .eq(ExamSpecialty::getYearSubjectId, yearSubjectId)
                .eq(ExamSpecialty::getCode, normalized)
                // excludeId 为 null 时不能拼接 ne(id, null)：
                // SQL 里 id <> NULL 恒为 UNKNOWN，一条也查不出来，查重永远通过
                .ne(excludeId != null, ExamSpecialty::getId, excludeId);

        if (examSpecialtyMapper.selectCount(wrapper) > 0) {
            throw new BizException(ResultCode.CONFLICT, "该科目下专业编码 " + normalized + " 已存在");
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

    /**
     * 编码去空白。
     *
     * <p>为什么单独处理：用户输入 {@code " BUILDING "} 时，如果不去空格，
     * 查重比较的是带空格的值，而唯一索引也会把 {@code "BUILDING"} 和
     * {@code " BUILDING "} 当成两个不同编码 —— 于是能插入两条"看起来一样"的记录。</p>
     */
    private String normalizeCode(String code) {
        return StringUtils.hasText(code) ? code.trim() : null;
    }
}
