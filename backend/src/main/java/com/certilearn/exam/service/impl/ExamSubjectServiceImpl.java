package com.certilearn.exam.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.certilearn.common.audit.UserNameResolver;
import com.certilearn.common.exception.BizException;
import com.certilearn.common.logging.OperationLog;
import com.certilearn.common.result.PageResult;
import com.certilearn.common.result.ResultCode;
import com.certilearn.exam.converter.admin.ExamSubjectAdminConverter;
import com.certilearn.exam.dto.ExamSubjectQuery;
import com.certilearn.exam.dto.ExamSubjectSaveDTO;
import com.certilearn.exam.entity.ExamProject;
import com.certilearn.exam.entity.ExamSubject;
import com.certilearn.exam.enums.DisplayStatus;
import com.certilearn.exam.mapper.ExamProjectMapper;
import com.certilearn.exam.mapper.ExamSubjectMapper;
import com.certilearn.exam.service.ExamSubjectService;
import com.certilearn.exam.vo.admin.ExamSubjectAdminVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 考试科目业务实现。
 *
 * <h3>本模块和年度模块的三个关键差别</h3>
 * <table border="1">
 *   <caption>对照</caption>
 *   <tr><th>点</th><th>年度模块</th><th>科目模块（本类）</th></tr>
 *   <tr><td>列表关联字段</td><td>用 JOIN，因为要按项目名筛选</td>
 *       <td>用批量补查，因为只展示不筛选</td></tr>
 *   <tr><td>被谁引用</td><td>被年度科目引用（{@code project_year_id}）</td>
 *       <td>被年度科目引用（{@code subject_id}）</td></tr>
 *   <tr><td>引用后能做什么</td><td>不能换项目、不能删除</td>
 *       <td>同左 —— 但原因不同，见下</td></tr>
 * </table>
 *
 * <h3>为什么科目被引用后不能换项目</h3>
 * <p>年度科目挂在年度下，年度又属于某个项目。科目换项目后，
 * 那些引用它的年度科目仍留在原项目的年度里，于是出现：</p>
 * <pre>
 * 项目 A 的 2026 年度
 *   └── 年度科目：建设工程经济
 *         └── subject_id → 指向一个 project_id = 项目B 的科目   ← 错乱
 * </pre>
 *
 * <p>这与年度模块的「已有年度科目时不能换所属项目」是同一个问题的两个方向，
 * 所以两边的校验互为镜像。</p>
 */
@Service
public class ExamSubjectServiceImpl implements ExamSubjectService {

    private static final Logger log = LoggerFactory.getLogger(ExamSubjectServiceImpl.class);

    private final ExamSubjectMapper examSubjectMapper;
    private final ExamProjectMapper examProjectMapper;
    private final UserNameResolver userNameResolver;

    public ExamSubjectServiceImpl(ExamSubjectMapper examSubjectMapper,
                                  ExamProjectMapper examProjectMapper,
                                 UserNameResolver userNameResolver) {
        this.examSubjectMapper = examSubjectMapper;
        this.examProjectMapper = examProjectMapper;
        this.userNameResolver = userNameResolver;
    }

    // =====================================================================
    // 查询
    // =====================================================================

    /**
     * 分页查询，项目名用「批量补查」而不是 JOIN。
     *
     * <p>完整流程（共 3 次 SQL）：</p>
     * <ol>
     *   <li>用 Wrapper 分页查科目 —— 插件会执行 2 条：
     *       {@code SELECT COUNT(*)} 和带 {@code LIMIT} 的取数 SQL</li>
     *   <li>收集去重后的 projectId（内存操作，不查库）</li>
     *   <li>一次 {@code selectByIds} 查回这些项目 —— 1 条</li>
     *   <li>在内存里按 id 建映射，逐条填进 VO（不查库）</li>
     * </ol>
     *
     * <p>这 3 次是<b>固定</b>的，不随页大小变化。若改成循环里逐条查项目，
     * 就退化成 N+1（10 条 = 12 次查询，100 条 = 102 次）。</p>
     */
    @Override
    public PageResult<ExamSubjectAdminVO> page(ExamSubjectQuery query) {
        ExamSubjectQuery criteria = query == null ? new ExamSubjectQuery() : query;
        criteria.setStatus(normalizeFilter(criteria.getStatus()));
        if (criteria.getStatus() != null) {
            checkStatusValue(criteria.getStatus());
        }
        if (criteria.getKeyword() != null) {
            criteria.setKeyword(criteria.getKeyword().trim());
        }

        LambdaQueryWrapper<ExamSubject> wrapper = new LambdaQueryWrapper<ExamSubject>()
                .eq(criteria.getProjectId() != null, ExamSubject::getProjectId, criteria.getProjectId())
                // 关键字同时匹配名称或编码，必须用 and(...) 把 OR 包起来，
                // 否则会变成 "project_id = ? AND name LIKE ? OR code LIKE ?"，
                // 项目条件被 OR 绕过，查出别的项目的科目
                .and(StringUtils.hasText(criteria.getKeyword()),
                        w -> w.like(ExamSubject::getName, criteria.getKeyword())
                                .or()
                                .like(ExamSubject::getCode, criteria.getKeyword()))
                .eq(StringUtils.hasText(criteria.getStatus()), ExamSubject::getStatus, criteria.getStatus())
                // 排序用 id 兜底，保证翻页结果稳定（相同名称时不会重复或遗漏）
                .orderByAsc(ExamSubject::getProjectId)
                .orderByAsc(ExamSubject::getId);

        IPage<ExamSubject> page = examSubjectMapper.selectPage(
                new Page<>(criteria.getPageNum(), criteria.getPageSize()), wrapper);

        // 取出本页的数据。注意 selectPage 一行背后是 2 条 SQL：
        //   SELECT COUNT(*) ...  → 总数，前端用来算总页数
        //   SELECT ... LIMIT 0,10 → 本页 10 条记录
        // 这里拿到的是 entity（只有 project_id），还没有项目名。
        List<ExamSubject> records = page.getRecords();
        if (records.isEmpty()) {
            // 空页直接返回，省掉一次无意义的项目查询
            return PageResult.of(page, ExamSubjectAdminConverter::toVO);
        }

        // 补项目名。注意不是「循环里一条条查」——那是 N+1（算上 COUNT 和取数，10 条要 12 次）。
        // loadProjects 内部做了两件事：
        //   ① 把这页的 project_id 去重（10 条科目可能只涉及 1~2 个项目）
        //   ② 一次 WHERE id IN (1001, 1002) 全部查回，再在内存里建成 Map
        // 结果：不管一页 10 条还是 100 条，都只多 1 次 SQL。
        // Map 的 key 是项目ID，下面按 entity.getProjectId() 直接取，无需再查库。
        Map<Long, ExamProject> projectMap = loadProjects(records);
        PageResult<ExamSubjectAdminVO> result = PageResult.of(page, entity -> {
            ExamProject project = projectMap.get(entity.getProjectId());
            return ExamSubjectAdminConverter.toVO(entity,
                    project == null ? null : project.getName(),
                    project == null ? null : project.getCode());
        });
        userNameResolver.fill(result.getList(),
                ExamSubjectAdminVO::getCreatedBy, ExamSubjectAdminVO::setCreatedByName,
                ExamSubjectAdminVO::getUpdatedBy, ExamSubjectAdminVO::setUpdatedByName);
        return result;
    }

    @Override
    public ExamSubjectAdminVO detail(Long id) {
        ExamSubject entity = requireSubject(id, false);
        // 项目可能已被逻辑删除，此时项目字段为 null，前端兜底展示
        ExamProject project = examProjectMapper.selectById(entity.getProjectId());
        ExamSubjectAdminVO vo = ExamSubjectAdminConverter.toVO(entity,
                project == null ? null : project.getName(),
                project == null ? null : project.getCode());
        userNameResolver.fill(List.of(vo),
                ExamSubjectAdminVO::getCreatedBy, ExamSubjectAdminVO::setCreatedByName,
                ExamSubjectAdminVO::getUpdatedBy, ExamSubjectAdminVO::setUpdatedByName);
        return vo;
    }

    // =====================================================================
    // 写操作
    // =====================================================================

    /**
     * 新建。
     *
     * <p>校验顺序：状态值（纯内存，最便宜）→ 项目存在（查库）→ 编码唯一（查库）。
     * 项目存在必须先于编码唯一 —— 项目都不存在时提示「编码已存在」会让人困惑。</p>
     */
    @Override
    @OperationLog(module = "exam", operation = "新增考试科目",
            type = OperationLog.OperationType.CREATE, targetType = "exam_subject")
    public Long create(ExamSubjectSaveDTO dto) {
        checkStatusValue(dto.getStatus());
        requireProject(dto.getProjectId());
        checkCodeUnique(dto.getProjectId(), dto.getCode(), null);

        ExamSubject entity = ExamSubjectAdminConverter.toEntity(dto);
        // 新增不接受外部指定的 id，一律由 MP 的 ASSIGN_ID 生成
        entity.setId(null);
        entity.setProjectId(dto.getProjectId());

        examSubjectMapper.insert(entity);
        log.info("新建考试科目 projectId={} code={} id={}",
                entity.getProjectId(), entity.getCode(), entity.getId());
        return entity.getId();
    }

    /**
     * 修改。
     *
     * <p>三处与新增不同：</p>
     * <ol>
     *   <li>用 {@code FOR UPDATE} 取原记录，锁住到事务结束</li>
     *   <li>唯一性检查排除自身</li>
     *   <li>id 用路径参数覆盖，防止请求体指定别的记录</li>
     * </ol>
     *
     * <p><b>为什么要加锁：</b>「检查是否被年度科目引用」与「更新 project_id」之间
     * 存在时间窗口。在这段窗口里，另一个请求可能插入一条引用该科目的年度科目，
     * 于是判断「没有引用 → 可以换项目」失效，最终写出错乱数据。
     * 而这类错误不会让接口报错，{@code rows} 仍是 1。</p>
     */
    @Override
    @OperationLog(module = "exam", operation = "修改考试科目",
            type = OperationLog.OperationType.UPDATE, targetType = "exam_subject")
    @Transactional
    public void update(Long id, ExamSubjectSaveDTO dto) {
        ExamSubject current = requireSubject(id, true);
        checkStatusValue(dto.getStatus());
        requireProject(dto.getProjectId());

        boolean projectChanged = !Objects.equals(current.getProjectId(), dto.getProjectId());
        if (projectChanged && examSubjectMapper.existsActiveYearSubject(id)) {
            throw new BizException(ResultCode.CONFLICT, "该科目已被年度科目引用，无法更换所属项目");
        }
        checkCodeUnique(dto.getProjectId(), dto.getCode(), id);

        ExamSubject entity = ExamSubjectAdminConverter.toEntity(dto);
        entity.setId(id);

        int rows = examSubjectMapper.updateById(entity);
        if (rows == 0) {
            // 已持有行锁，正常不会走到；保留作为兜底
            throw new BizException(ResultCode.NOT_FOUND, "考试科目不存在或已被删除");
        }
        log.info("修改考试科目 id={} projectId={} code={}", id, entity.getProjectId(), entity.getCode());
    }

    /**
     * 删除（逻辑删除）。
     *
     * <p>被引用时拒绝，不做静默级联删除 —— 删掉科目会让年度科目指向不存在的记录。
     * 运营需要先解除年度科目的关联，再回来删科目。</p>
     */
    @Override
    @OperationLog(module = "exam", operation = "删除考试科目",
            type = OperationLog.OperationType.DELETE, targetType = "exam_subject")
    @Transactional
    public void delete(Long id) {
        requireSubject(id, true);
        if (examSubjectMapper.existsActiveYearSubject(id)) {
            throw new BizException(ResultCode.CONFLICT, "该科目已被年度科目引用，无法删除");
        }
        int rows = examSubjectMapper.deleteById(id);
        if (rows == 0) {
            throw new BizException(ResultCode.NOT_FOUND, "考试科目不存在或已被删除");
        }
        log.info("删除考试科目 id={}", id);
    }

    // =====================================================================
    // 私有方法
    // =====================================================================

    /**
     * 批量加载本页涉及的项目，避免 N+1。
     *
     * <p>一页 10 条科目通常只涉及 1~2 个项目，去重后一次 IN 查询即可。
     * 注意 {@code selectBatchIds} 会自动追加 {@code deleted = 0}，
     * 所以已删除的项目查不出来 —— 调用方按 null 处理。</p>
     */
    private Map<Long, ExamProject> loadProjects(List<ExamSubject> subjects) {
        Set<Long> projectIds = subjects.stream()
                .map(ExamSubject::getProjectId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (projectIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return examProjectMapper.selectByIds(projectIds).stream()
                .collect(Collectors.toMap(ExamProject::getId, Function.identity()));
    }

    /**
     * 按主键取科目，不存在抛 404。
     *
     * @param forUpdate 是否加行锁。修改/删除传 true，查询传 false
     */
    private ExamSubject requireSubject(Long id, boolean forUpdate) {
        if (id == null || id <= 0) {
            throw new BizException(ResultCode.BAD_REQUEST, "科目ID必须大于 0");
        }
        ExamSubject entity = forUpdate
                ? examSubjectMapper.selectActiveForUpdate(id)
                : examSubjectMapper.selectById(id);
        if (entity == null) {
            throw new BizException(ResultCode.NOT_FOUND, "考试科目不存在");
        }
        return entity;
    }

    /**
     * 校验所属项目存在且未删除。
     *
     * <p>{@code selectById} 会自动带 {@code deleted = 0}，所以已删除的项目返回 null，
     * 等价于「不存在」。表上没有物理外键，孤立 project_id 能插进去，必须应用层校验。</p>
     */
    private void requireProject(Long projectId) {
        if (projectId == null || projectId <= 0) {
            throw new BizException(ResultCode.BAD_REQUEST, "所属项目ID必须大于 0");
        }
        if (examProjectMapper.selectById(projectId) == null) {
            throw new BizException(ResultCode.NOT_FOUND, "考试项目不存在");
        }
    }

    /**
     * 校验同项目内编码唯一。
     *
     * <p>对应表上的 {@code uk_project_code(project_id, code)}。
     * <b>条件必须同时包含 projectId</b>：只按 code 查会把其他项目的同编码误判为重复。</p>
     *
     * <p>编码为空时跳过 —— 表上 code 允许 NULL，MySQL 唯一索引允许多个 NULL。</p>
     *
     * <p>应用层预检负责给出友好提示；并发绕过预检的情况由数据库唯一索引兜底，
     * 抛 {@code DuplicateKeyException}，经全局处理器转成 409。</p>
     *
     * @param excludeId 修改场景传自身 id（否则「只改名称不改编码」会误判重复）；
     *                  新增场景传 null
     */
    private void checkCodeUnique(Long projectId, String code, Long excludeId) {
        if (!StringUtils.hasText(code)) {
            return;
        }
        LambdaQueryWrapper<ExamSubject> wrapper = new LambdaQueryWrapper<ExamSubject>()
                .eq(ExamSubject::getProjectId, projectId)
                .eq(ExamSubject::getCode, code)
                // excludeId 为 null 时不能拼接 ne(id, null)：
                // SQL 里 id <> NULL 恒为 UNKNOWN，一条也查不出来，查重会永远通过
                .ne(excludeId != null, ExamSubject::getId, excludeId);

        if (examSubjectMapper.selectCount(wrapper) > 0) {
            throw new BizException(ResultCode.CONFLICT, "该项目下科目编码 " + code + " 已存在");
        }
    }

    /** 展示状态取值校验。枚举是唯一真相，不用 @Pattern 抄第二遍取值。 */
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
