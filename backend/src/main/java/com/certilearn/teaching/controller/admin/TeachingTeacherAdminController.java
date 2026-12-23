package com.certilearn.teaching.controller.admin;

import com.certilearn.common.result.PageResult;
import com.certilearn.common.result.Result;
import com.certilearn.teaching.dto.TeachingTeacherQuery;
import com.certilearn.teaching.dto.TeachingTeacherSaveDTO;
import com.certilearn.teaching.service.TeachingTeacherService;
import com.certilearn.teaching.vo.admin.TeachingTeacherAdminVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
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
 * 管理端讲师接口 —— <b>教学运营后台</b>。
 *
 * <p>实际前缀是 {@code /api/teaching/teachers}，{@code /api} 来自
 * {@code server.servlet.context-path}，这里不要再写。</p>
 *
 * <h3>Controller 的职责边界</h3>
 * <p>只做三件事：收参数、调 Service、包装返回。业务规则都在 Service，
 * 最关键是"被课程引用时不能删除"。</p>
 */
@Tag(name = "教学体系-讲师（管理端）", description = "讲师档案维护，教学体系的起点")
@RestController
@RequestMapping("/teaching/teachers")
public class TeachingTeacherAdminController {

    private final TeachingTeacherService teacherService;

    public TeachingTeacherAdminController(TeachingTeacherService teacherService) {
        this.teacherService = teacherService;
    }

    /**
     * 分页查询讲师。
     *
     * <p>返回结果含 {@code courseCount}：被多少课程引用。运营删除前
     * 据此判断影响范围。</p>
     */
    @Operation(summary = "分页查询讲师",
            description = "支持按关键字（姓名/擅长领域）、合作类型、状态筛选；按 ID 升序；含课程引用数")
    @PreAuthorize("hasAuthority(T(com.certilearn.security.PermissionCodes).TEACHER_VIEW)")
    @GetMapping
    public Result<PageResult<TeachingTeacherAdminVO>> page(
            @Parameter(description = "查询条件，分页参数有默认值")
            @Valid TeachingTeacherQuery query) {
        return Result.ok(teacherService.page(query));
    }

    @Operation(summary = "查询讲师详情")
    @PreAuthorize("hasAuthority(T(com.certilearn.security.PermissionCodes).TEACHER_VIEW)")
    @GetMapping("/{id}")
    public Result<TeachingTeacherAdminVO> detail(
            @Parameter(description = "讲师ID", required = true)
            @PathVariable @Positive Long id) {
        return Result.ok(teacherService.detail(id));
    }

    /**
     * 新增讲师。
     *
     * <p>返回字符串 ID 而不是数字：雪花 ID 是 19 位，超过 JavaScript 的
     * 安全整数范围，直接返回数字会让前端拿到末几位被篡改的 ID。</p>
     */
    @Operation(summary = "新增讲师",
            description = "合作类型为 INTERNAL/EXTERNAL，状态为 ENABLED/DISABLED；返回字符串ID")
    @PreAuthorize("hasAuthority(T(com.certilearn.security.PermissionCodes).TEACHER_ADD)")
    @PostMapping
    public Result<String> create(
            @Parameter(description = "讲师信息", required = true)
            @RequestBody @Valid TeachingTeacherSaveDTO dto) {
        return Result.ok(teacherService.create(dto).toString());
    }

    @Operation(summary = "修改讲师",
            description = "以路径 id 为准，请求体里的 id 会被忽略")
    @PreAuthorize("hasAuthority(T(com.certilearn.security.PermissionCodes).TEACHER_UPDATE)")
    @PutMapping("/{id}")
    public Result<Void> update(
            @Parameter(description = "讲师ID", required = true)
            @PathVariable @Positive Long id,
            @Parameter(description = "讲师信息", required = true)
            @RequestBody @Valid TeachingTeacherSaveDTO dto) {
        teacherService.update(id, dto);
        return Result.ok();
    }

    /**
     * 删除讲师（逻辑删除）。
     *
     * <p><b>被课程引用时返回 409</b>，错误信息带上课程数量。</p>
     */
    @Operation(summary = "删除讲师",
            description = "逻辑删除；被课程引用时拒绝，错误信息含引用数量")
    @PreAuthorize("hasAuthority(T(com.certilearn.security.PermissionCodes).TEACHER_DELETE)")
    @DeleteMapping("/{id}")
    public Result<Void> delete(
            @Parameter(description = "讲师ID", required = true)
            @PathVariable @Positive Long id) {
        teacherService.delete(id);
        return Result.ok();
    }
}
