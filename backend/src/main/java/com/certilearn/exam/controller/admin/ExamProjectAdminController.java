package com.certilearn.exam.controller.admin;

import com.certilearn.common.result.PageResult;
import com.certilearn.common.result.Result;
import com.certilearn.exam.dto.ExamProjectQuery;
import com.certilearn.exam.dto.ExamProjectSaveDTO;
import com.certilearn.exam.service.ExamProjectService;
import com.certilearn.exam.vo.admin.ExamProjectAdminVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 考试项目管理接口 —— <b>教学运营后台</b>（原型 T02）。
 *
 * <h3>路径约定</h3>
 * <p>{@code application.yml} 中已配置 {@code server.servlet.context-path: /api}，
 * 因此这里<b>只写</b> {@code /exam/projects}，实际暴露为 {@code /api/exam/projects}。
 * 若此处再写 {@code /api}，路径会变成 {@code /api/api/exam/projects}。</p>
 *
 * <h3>为什么要单独建 {@code controller.admin} 包</h3>
 * <p>与 {@code vo.admin} / {@code converter.admin} 保持同一套「按 API 面拆分」的划分。
 * 学员端接口将放在 {@code controller.portal} 下，路径前缀为 {@code /portal}，
 * 这样从 URL 就能看出调用方是后台还是 C 端，也便于将来按前缀给两组接口分别加鉴权策略。</p>
 *
 * <h3>Controller 的职责边界</h3>
 * <p>只做三件事：<b>收参数</b>（含 {@code @Valid} 触发校验）、<b>调 Service</b>、
 * <b>用 {@link Result} 包装返回</b>。不写任何业务逻辑、不做数据转换、不拼 SQL。
 * 判断标准很简单：如果把 HTTP 换成 RPC 或定时任务，这层的大部分代码应该整个消失，
 * 而业务依然完整——那说明业务没漏在这一层。</p>
 *
 * <h3>RESTful 语义</h3>
 * <table border="1">
 *   <caption>接口与 HTTP 方法的对应</caption>
 *   <tr><th>操作</th><th>方法</th><th>路径</th><th>幂等</th></tr>
 *   <tr><td>分页查询</td><td>GET</td><td>/exam/projects</td><td>是</td></tr>
 *   <tr><td>查详情</td><td>GET</td><td>/exam/projects/{id}</td><td>是</td></tr>
 *   <tr><td>新建</td><td>POST</td><td>/exam/projects</td><td>否</td></tr>
 *   <tr><td>全量修改</td><td>PUT</td><td>/exam/projects/{id}</td><td>是</td></tr>
 *   <tr><td>删除</td><td>DELETE</td><td>/exam/projects/{id}</td><td>是</td></tr>
 * </table>
 *
 * <p>关于 PUT 的语义澄清：REST 规范中 PUT 表示全量替换，而本项目 Service 的
 * {@code updateById} 只更新非 null 字段，实质是"局部更新"（PATCH 语义）。
 * 这里仍用 PUT 有两个理由：一是前端表单单次提交全量字段，调用方无感知；
 * 二是 PATCH 在部分网关/代理上支持不佳。这个偏差是有意为之，不是疏漏。</p>
 */
@Tag(name = "考试项目（管理端）", description = "考试项目的增删改查，对应原型 T02")
@RestController
@RequestMapping("/exam/projects")
public class ExamProjectAdminController {

    private final ExamProjectService examProjectService;

    /**
     * 构造器注入。
     *
     * <p>单构造器时 Spring 4.3+ 无需 {@code @Autowired}，依赖声明为 {@code final}
     * 保证对象创建后不可变；同时脱离容器可直接 {@code new} 出来做单元测试。</p>
     */
    public ExamProjectAdminController(ExamProjectService examProjectService) {
        this.examProjectService = examProjectService;
    }

    /**
     * 分页查询考试项目列表。
     *
     * <p>查询条件通过 query string 传递（{@code ?pageNum=1&pageSize=10&keyword=建造}），
     * 因此 {@link ExamProjectQuery} 不加 {@code @RequestBody}，Spring 会按字段名从
     * 请求参数中逐项绑定。</p>
     *
     * <p>{@code @Valid} 触发 DTO 上的分页参数校验（如 {@code pageSize <= 100}）。
     * 校验失败抛 {@code MethodArgumentNotValidException}，由全局异常处理器转成 400。</p>
     *
     * @param query 查询条件与分页参数
     * @return 统一响应，{@code data} 为分页结果
     */
    @Operation(
            summary = "分页查询考试项目",
            description = "支持按关键字（匹配名称或编码）、状态、主推年度筛选；按排序值升序、创建时间倒序排列")
    @PreAuthorize("hasAuthority(T(com.certilearn.security.PermissionCodes).PROJECT_VIEW)")
    @GetMapping
    public Result<PageResult<ExamProjectAdminVO>> page(
            @Parameter(description = "查询条件，分页参数有默认值")
            @Valid ExamProjectQuery query) {
        return Result.ok(examProjectService.page(query));
    }

    /**
     * 按主键查询详情。
     *
     * @param id 项目ID（雪花ID，19 位）
     * @return 统一响应，{@code data} 为项目详情
     */
    @Operation(summary = "查询考试项目详情")
    @PreAuthorize("hasAuthority(T(com.certilearn.security.PermissionCodes).PROJECT_VIEW)")
    @GetMapping("/{id}")
    public Result<ExamProjectAdminVO> detail(
            @Parameter(description = "考试项目ID", required = true)
            @PathVariable Long id) {
        return Result.ok(examProjectService.detail(id));
    }

    /**
     * 新建考试项目。
     *
     * <p>{@code @RequestBody} 表示从请求体读取 JSON 并反序列化成 DTO；
     * {@code @Valid} 触发字段校验（如名称非空、长度限制）。
     * 校验失败时返回 400 并带上「字段名: 提示」。</p>
     *
     * <p>返回新建项目的 ID 而不是完整对象：调用方已知自己提交了什么，
     * 只需要拿到生成的 ID 用于后续跳转或刷新。</p>
     *
     * @param dto 项目信息
     * @return 统一响应，{@code data} 为新建项目的ID
     */
    @Operation(summary = "新建考试项目", description = "项目编码需唯一；编码为空时不校验唯一性")
    @PreAuthorize("hasAuthority(T(com.certilearn.security.PermissionCodes).PROJECT_ADD)")
    @PostMapping
    public Result<Long> create(
            @Parameter(description = "项目信息", required = true)
            @RequestBody @Valid ExamProjectSaveDTO dto) {
        return Result.ok(examProjectService.create(dto));
    }

    /**
     * 修改考试项目。
     *
     * <p><b>以路径上的 {@code id} 为准。</b>即使请求体里塞了别的 id，Service 层
     * 也会用路径值覆盖，防止越权修改其他项目（这一层不处理，交给 Service 是因为
     * 业务规则集中在一处，换调用方式时不会漏）。</p>
     *
     * @param id  项目ID
     * @param dto 项目信息
     * @return 成功响应，无数据
     */
    @Operation(summary = "修改考试项目", description = "路径 id 优先；未传的字段保持原值")
    @PreAuthorize("hasAuthority(T(com.certilearn.security.PermissionCodes).PROJECT_UPDATE)")
    @PutMapping("/{id}")
    public Result<Void> update(
            @Parameter(description = "考试项目ID", required = true)
            @PathVariable Long id,
            @Parameter(description = "项目信息", required = true)
            @RequestBody @Valid ExamProjectSaveDTO dto) {
        examProjectService.update(id, dto);
        return Result.ok();
    }

    /**
     * 删除考试项目（逻辑删除）。
     *
     * <p>实为 {@code UPDATE exam_project SET deleted = 1}，数据仍保留在表中，
     * 所有查询自动过滤。删除后同一编码无法再次使用（唯一索引仍被占用），
     * 属于已知限制，详见 {@code docs/database/table-design.md}。</p>
     *
     * @param id 项目ID
     * @return 成功响应，无数据
     */
    @Operation(summary = "删除考试项目", description = "逻辑删除，数据保留")
    @PreAuthorize("hasAuthority(T(com.certilearn.security.PermissionCodes).PROJECT_DELETE)")
    @DeleteMapping("/{id}")
    public Result<Void> delete(
            @Parameter(description = "考试项目ID", required = true)
            @PathVariable Long id) {
        examProjectService.delete(id);
        return Result.ok();
    }
}
