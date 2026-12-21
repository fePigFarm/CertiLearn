package com.certilearn.exam.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.certilearn.common.audit.UserNameResolver;
import com.certilearn.common.exception.BizException;
import com.certilearn.common.logging.OperationLog;
import com.certilearn.common.result.PageResult;
import com.certilearn.common.result.ResultCode;
import com.certilearn.exam.converter.admin.ExamProjectAdminConverter;
import com.certilearn.exam.dto.ExamProjectQuery;
import com.certilearn.exam.dto.ExamProjectSaveDTO;
import com.certilearn.exam.entity.ExamProject;
import com.certilearn.exam.mapper.ExamProjectMapper;
import com.certilearn.exam.service.ExamProjectService;
import com.certilearn.exam.vo.admin.ExamProjectAdminVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 考试项目业务服务实现。
 *
 * <h3>本类演示的四件事</h3>
 * <ol>
 *   <li><b>查询条件构造</b>：用 {@code LambdaQueryWrapper} 代替 XML 里的 {@code <if>} 标签</li>
 *   <li><b>业务校验</b>：唯一性、存在性检查放在 Service，不放 Controller 也不放 Mapper</li>
 *   <li><b>数据库约束与应用校验的分工</b>：两者都要，但作用不同（见 {@link #checkCodeUnique}）</li>
 *   <li><b>entity 不出本层</b>：所有对外返回都经过 Converter 转成 VO</li>
 * </ol>
 */
@Service
public class ExamProjectServiceImpl implements ExamProjectService {

    private static final Logger log = LoggerFactory.getLogger(ExamProjectServiceImpl.class);

    private final ExamProjectMapper examProjectMapper;
    private final UserNameResolver userNameResolver;

    /**
     * 构造器注入。
     *
     * <p>为什么不用 {@code @Autowired} 字段注入：构造器注入能让依赖声明为 {@code final}，
     * 对象创建后不可变；字段注入则允许对象在"半初始化"状态下被使用，且脱离 Spring 容器
     * 无法实例化（写单元测试时必须起容器或用反射注入）。</p>
     *
     * <p>Spring 4.3+ 起，单构造器可以省略 {@code @Autowired}。</p>
     */
    public ExamProjectServiceImpl(ExamProjectMapper examProjectMapper,
                                  UserNameResolver userNameResolver) {
        this.examProjectMapper = examProjectMapper;
        this.userNameResolver = userNameResolver;
    }

    // =====================================================================
    // 查询
    // =====================================================================

    /**
     * 分页查询。
     *
     * <p>{@code LambdaQueryWrapper} 的三个要点：</p>
     * <ol>
     *   <li><b>方法引用代替列名</b>：{@code ExamProject::getName} 由 MP 通过 {@code SerializedLambda}
     *       反解成 {@code name} 列，字段改名时编译报错；而 {@code QueryWrapper} 写字符串列名，
     *       改名后运行期才会报 {@code Unknown column}</li>
     *   <li><b>条件的第一个参数是开关</b>：{@code like(condition, column, value)} 中，condition 为
     *       false 时整个条件不拼接，等价于 XML 里的 {@code <if test="...">}</li>
     *   <li><b>括号分组</b>：{@code keyword} 要同时匹配名称或编码，必须用 {@code .and(w -> ...)}
     *       包起来，否则会变成 {@code (status = ? AND name LIKE ?) OR code LIKE ?}，
     *       导致状态条件被 OR 绕过</li>
     * </ol>
     */
    @Override
    public PageResult<ExamProjectAdminVO> page(ExamProjectQuery query) {
        LambdaQueryWrapper<ExamProject> wrapper = new LambdaQueryWrapper<>();

        // 关键字模糊匹配：名称 或 编码
        // 注意 and(...) 包裹，这是最容易写错的地方
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(ExamProject::getName, keyword)
                    .or()
                    .like(ExamProject::getCode, keyword));
        }

        // 精准筛选（condition 为 true 才拼接）
        wrapper.eq(StringUtils.hasText(query.getStatus()), ExamProject::getStatus, query.getStatus())
                .eq(query.getMainYear() != null, ExamProject::getMainYear, query.getMainYear());

        // 排序：先按业务排序值，再按创建时间倒序（新数据靠前）
        wrapper.orderByAsc(ExamProject::getSort)
                .orderByDesc(ExamProject::getCreatedAt);

        Page<ExamProject> page = examProjectMapper.selectPage(
                new Page<>(query.getPageNum(), query.getPageSize()), wrapper);

        // PageResult.of 内部做 entity → VO 的批量映射，避免此处手写 stream
        PageResult<ExamProjectAdminVO> result = PageResult.of(page, ExamProjectAdminConverter::toVO);
        // 回填创建人/更新人姓名（一次查询，避免 N+1）
        userNameResolver.fill(result.getList(),
                ExamProjectAdminVO::getCreatedBy, ExamProjectAdminVO::setCreatedByName,
                ExamProjectAdminVO::getUpdatedBy, ExamProjectAdminVO::setUpdatedByName);
        return result;
    }

    /**
     * 查详情。
     *
     * <p>查不到时抛 {@link BizException} 而不是返回 null：null 会被调用方忽略，
     * 最终以空指针的形式在很远的地方爆炸，堆栈指向的不是根因。主动抛异常能让问题
     * 在源头就带上明确语义（"项目不存在"，404）。</p>
     */
    @Override
    public ExamProjectAdminVO detail(Long id) {
        ExamProject entity = requireExisting(id);
        ExamProjectAdminVO vo = ExamProjectAdminConverter.toVO(entity);
        userNameResolver.fill(List.of(vo),
                ExamProjectAdminVO::getCreatedBy, ExamProjectAdminVO::setCreatedByName,
                ExamProjectAdminVO::getUpdatedBy, ExamProjectAdminVO::setUpdatedByName);
        return vo;
    }

    // =====================================================================
    // 写操作
    // =====================================================================

    /**
     * 新建。
     *
     * <p>流程：唯一性预检 → DTO 转 entity → 插入。{@code id} 由
     * {@code IdType.ASSIGN_ID} 在插入时生成并回填到 entity 上。</p>
     *
     * <p>{@code @OperationLog} 贴在这里的原因见 {@link OperationLog}：
     * Service 是业务边界，正常返回即成功、抛异常即失败，结果判断最准确。</p>
     */
    @Override
    @OperationLog(module = "exam", operation = "新增考试项目",
            type = OperationLog.OperationType.CREATE, targetType = "exam_project")
    public Long create(ExamProjectSaveDTO dto) {
        checkCodeUnique(dto.getCode(), null);

        ExamProject entity = ExamProjectAdminConverter.toEntity(dto);
        // 防调用方误传 id：新增场景 id 必须由 MP 生成，不接受外部指定
        entity.setId(null);
        // 兜底默认值。表里有 DEFAULT，但显式设置能让返回对象的状态完整，
        // 不必为了拿默认值再查一次库
        if (entity.getSort() == null) {
            entity.setSort(0);
        }

        examProjectMapper.insert(entity);
        log.info("新建考试项目 id={} name={}", entity.getId(), entity.getName());
        return entity.getId();
    }

    /**
     * 修改。
     *
     * <p>三个关键点：</p>
     * <ol>
     *   <li><b>路径参数覆盖 DTO 的 id</b>：以 URL 里的 id 为准，防止请求体传一个别的 id
     *       来改别人的数据</li>
     *   <li><b>先确认存在</b>：{@code updateById} 对不存在的记录返回 0 行而不报错，
     *       如果不检查，会静默失败</li>
     *   <li><b>唯一性检查要排除自己</b>：否则「不改编码只改名称」也会被判定为重复</li>
     * </ol>
     *
     * <p>注意 {@code updateById} 只更新<b>非 null</b> 字段。所以这段代码实际是"局部更新"语义：
     * DTO 里没传的字段保持库中原值。若要把某字段改成 null，需改用
     * {@code LambdaUpdateWrapper.set(field, null)}。</p>
     */
    @Override
    @OperationLog(module = "exam", operation = "修改考试项目",
            type = OperationLog.OperationType.UPDATE, targetType = "exam_project")
    public void update(Long id, ExamProjectSaveDTO dto) {
        requireExisting(id);
        checkCodeUnique(dto.getCode(), id);

        ExamProject entity = ExamProjectAdminConverter.toEntity(dto);
        entity.setId(id);

        int rows = examProjectMapper.updateById(entity);
        if (rows == 0) {
            // 理论上不会走到：前面已确认存在，且防全表插件不会拦带 id 的更新。
            // 但保留检查，避免并发删除导致的静默失败
            throw new BizException(ResultCode.NOT_FOUND, "考试项目不存在或已被删除");
        }
        log.info("修改考试项目 id={} name={}", id, entity.getName());
    }

    /**
     * 逻辑删除。
     *
     * <p>{@code deleteById} 被 MP 改写成 {@code UPDATE ... SET deleted = 1}，
     * 记录仍在表中，只是所有查询会自动带上 {@code deleted = 0} 过滤。</p>
     */
    @Override
    @OperationLog(module = "exam", operation = "删除考试项目",
            type = OperationLog.OperationType.DELETE, targetType = "exam_project")
    public void delete(Long id) {
        requireExisting(id);

        int rows = examProjectMapper.deleteById(id);
        if (rows == 0) {
            throw new BizException(ResultCode.NOT_FOUND, "考试项目不存在或已被删除");
        }
        log.info("删除考试项目 id={}", id);
    }

    // =====================================================================
    // 私有校验
    // =====================================================================

    /**
     * 按主键取实体，不存在则抛 404。
     *
     * @param id 项目ID
     * @return 数据库实体
     * @throws BizException 不存在时
     */
    private ExamProject requireExisting(Long id) {
        if (id == null) {
            throw new BizException(ResultCode.BAD_REQUEST, "项目ID不能为空");
        }
        ExamProject entity = examProjectMapper.selectById(id);
        if (entity == null) {
            throw new BizException(ResultCode.NOT_FOUND, "考试项目不存在");
        }
        return entity;
    }

    /**
     * 校验项目编码唯一。
     *
     * <h3>为什么应用层校验和数据库唯一索引都要有</h3>
     * <table border="1">
     *   <caption>两者的分工</caption>
     *   <tr><th>手段</th><th>能给出什么</th><th>做不到什么</th></tr>
     *   <tr><td>应用层预检（本方法）</td>
     *       <td>友好提示：「项目编码 JZS-01 已存在」</td>
     *       <td>并发下不可靠：两个请求同时通过预检，都能插入</td></tr>
     *   <tr><td>数据库唯一索引 {@code uk_code}</td>
     *       <td>并发下也绝对不重复，是最终防线</td>
     *       <td>报错信息是 SQL 层面的，用户看不懂</td></tr>
     * </table>
     *
     * <p>所以正确做法是<b>两者都要</b>：预检负责用户体验，唯一索引负责数据正确性。
     * 并发导致的漏网之鱼会抛 {@code DuplicateKeyException}，由
     * {@code GlobalExceptionHandler} 兜底转成 409。</p>
     *
     * @param code      待校验编码，为空时跳过（表中 code 允许 null）
     * @param excludeId 排除的项目ID，修改场景传自身 id；新增场景传 null
     */
    private void checkCodeUnique(String code, Long excludeId) {
        if (!StringUtils.hasText(code)) {
            return;
        }
        LambdaQueryWrapper<ExamProject> wrapper = new LambdaQueryWrapper<ExamProject>()
                .eq(ExamProject::getCode, code)
                // ne(id, excludeId) 在 excludeId 为 null 时也会拼接 "id <> null"，
                // 结果恒为 false，导致查不出任何记录——所以必须条件拼接
                .ne(excludeId != null, ExamProject::getId, excludeId);

        if (examProjectMapper.selectCount(wrapper) > 0) {
            throw new BizException(ResultCode.CONFLICT, "项目编码 " + code + " 已存在");
        }
    }
}
