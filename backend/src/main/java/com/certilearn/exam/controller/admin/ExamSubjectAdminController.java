package com.certilearn.exam.controller.admin;

import com.certilearn.common.result.PageResult;
import com.certilearn.common.result.Result;
import com.certilearn.exam.dto.ExamSubjectQuery;
import com.certilearn.exam.dto.ExamSubjectSaveDTO;
import com.certilearn.exam.service.ExamSubjectService;
import com.certilearn.exam.vo.admin.ExamSubjectAdminVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import jakarta.validation.constraints.Positive;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端考试科目接口 —— <b>教学运营后台</b>（原型 T04）。
 *
 * <p>实际前缀是 {@code /api/exam/subjects}，{@code /api} 来自
 * {@code server.servlet.context-path}，这里不要再写。</p>
 *
 * <h3>为什么是平铺路径，而不是挂在项目或年度下</h3>
 * <p>原型 T04 是独立菜单页：表格有「所属项目」列，表单能选项目，支持跨项目搜索。
 * 科目不是「项目详情页的子区域」，所以用 {@code /exam/subjects}，
 * {@code projectId} 只作为查询条件和表单字段。</p>
 *
 * <p>这和年度接口的取舍一致。反过来，如果将来出现「只看某项目下的科目」
 * 这种严格从属的页面，用 {@code /exam/projects/{id}/subjects} 也合理 ——
 * 关键是路径要匹配真实的信息结构，而不是套用固定模板。</p>
 *
 * <h3>Controller 的职责边界</h3>
 * <p>只做三件事：收参数（含 {@code @Valid} 触发校验）、调 Service、
 * 用 {@link Result} 包装。所有业务规则（项目是否存在、编码是否重复、
 * 是否已被年度引用）都在 Service，HTTP 换成 RPC 或定时任务时业务依然完整。</p>
 *
 * <p>路径组织不等于权限校验。本模块尚未接入登录，用户数据权限留待 RBAC 阶段。</p>
 */
@Tag(name = "考试科目（管理端）", description = "考试科目的增删改查，对应原型 T04")
@RestController
@RequestMapping("/exam/subjects")
public class ExamSubjectAdminController {

    private final ExamSubjectService examSubjectService;

    public ExamSubjectAdminController(ExamSubjectService examSubjectService) {
        this.examSubjectService = examSubjectService;
    }

    /**
     * 分页查询科目。
     *
     * <p>查询条件通过 query string 传递（{@code ?pageNum=1&projectId=1001&keyword=经济}），
     * 所以 {@link ExamSubjectQuery} 不加 {@code @RequestBody}。</p>
     *
     * <p>{@code @Valid} 触发分页参数校验（如 {@code pageSize <= 100}）。
     * 校验失败抛 {@code HandlerMethodValidationException}，
     * 由全局异常处理器转成 400 并带上字段名。</p>
     */
    @Operation(summary = "分页查询考试科目",
            description = "支持跨项目查询，按所属项目、科目名称或编码、展示状态筛选；"
                    + "返回结果含所属项目名称与编码")
    @PreAuthorize("hasAuthority(T(com.certilearn.security.PermissionCodes).SUBJECT_VIEW)")
    @GetMapping
    public Result<PageResult<ExamSubjectAdminVO>> page(@Valid ExamSubjectQuery query) {
        return Result.ok(examSubjectService.page(query));
    }

    /**
     * 查询详情。
     *
     * <p>{@code @Positive} 让 {@code /exam/subjects/0} 或负数在参数转换阶段就被拒，
     * 不会进入 Service。注意它抛的是 {@code HandlerMethodValidationException}（400），
     * 而不是 Service 里的 {@code BizException}。</p>
     */
    @Operation(summary = "查询考试科目详情")
    @PreAuthorize("hasAuthority(T(com.certilearn.security.PermissionCodes).SUBJECT_VIEW)")
    @GetMapping("/{id}")
    public Result<ExamSubjectAdminVO> detail(@PathVariable @Positive Long id) {
        return Result.ok(examSubjectService.detail(id));
    }

    /**
     * 新建科目。
     *
     * <p>返回字符串 ID 而不是数字：雪花 ID 是 19 位长整型，
     * 超过 JavaScript 的 {@code Number.MAX_SAFE_INTEGER}（16 位），
     * 直接返回数字会让前端拿到末几位被篡改的 ID，且不报错。</p>
     */
    @Operation(summary = "创建考试科目",
            description = "同一项目下科目编码不能重复；编码可为空。返回字符串ID，避免 JS 精度丢失")
    @PreAuthorize("hasAuthority(T(com.certilearn.security.PermissionCodes).SUBJECT_ADD)")
    @PostMapping
    public Result<String> create(@RequestBody @Valid ExamSubjectSaveDTO dto) {
        return Result.ok(examSubjectService.create(dto).toString());
    }

    /**
     * 修改科目。
     *
     * <p>以路径 {@code id} 为准，请求体里的 id 会被 Service 忽略，
     * 防止「路径指向 A、请求体写 B」去改别的记录。</p>
     *
     * <p>被年度科目引用时不能换项目 —— 这条规则在 Service 里查库判断，
     * 这里只负责把结果（409 或成功）交给前端。</p>
     */
    @Operation(summary = "修改考试科目",
            description = "必填字段须完整提交；description 为 null 或省略时清空。"
                    + "已被年度科目引用时不能更换所属项目")
    @PreAuthorize("hasAuthority(T(com.certilearn.security.PermissionCodes).SUBJECT_UPDATE)")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable @Positive Long id,
                               @RequestBody @Valid ExamSubjectSaveDTO dto) {
        examSubjectService.update(id, dto);
        return Result.ok();
    }

    /**
     * 删除科目（逻辑删除）。
     *
     * <p>实为 {@code UPDATE exam_subject SET deleted = 1}，记录仍留在表中。
     * 被年度科目引用时拒绝删除，运营需要先解除年度科目的关联。</p>
     */
    @Operation(summary = "删除考试科目",
            description = "逻辑删除；已被年度科目引用时拒绝，不做级联删除")
    @PreAuthorize("hasAuthority(T(com.certilearn.security.PermissionCodes).SUBJECT_DELETE)")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable @Positive Long id) {
        examSubjectService.delete(id);
        return Result.ok();
    }
}
