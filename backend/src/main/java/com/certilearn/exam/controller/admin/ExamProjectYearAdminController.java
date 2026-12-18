package com.certilearn.exam.controller.admin;

import com.certilearn.common.result.PageResult;
import com.certilearn.common.result.Result;
import com.certilearn.exam.dto.ExamProjectYearQuery;
import com.certilearn.exam.dto.ExamProjectYearSaveDTO;
import com.certilearn.exam.service.ExamProjectYearService;
import com.certilearn.exam.vo.admin.ExamProjectYearAdminVO;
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
 * 管理端年度接口。实际前缀为 /api/exam/years，/api 来自 context-path。
 * projectId 是筛选/表单字段，不要求调用者从项目详情页进入。
 * 路径组织不等于权限校验；用户数据权限留待登录模块接入。
 */
@Tag(name = "考试年度（管理端）")
@RestController
@RequestMapping("/exam/years")
public class ExamProjectYearAdminController {

    private final ExamProjectYearService examProjectYearService;

    public ExamProjectYearAdminController(ExamProjectYearService examProjectYearService) {
        this.examProjectYearService = examProjectYearService;
    }

    @Operation(summary = "分页查询考试年度",
            description = "支持跨项目查询，按项目ID、项目名或编码、年份、报名状态、展示状态筛选")
    @PreAuthorize("hasAuthority(T(com.certilearn.security.PermissionCodes).YEAR_VIEW)")
    @GetMapping
    public Result<PageResult<ExamProjectYearAdminVO>> page(@Valid ExamProjectYearQuery query) {
        return Result.ok(examProjectYearService.page(query));
    }

    @Operation(summary = "查询考试年度详情")
    @PreAuthorize("hasAuthority(T(com.certilearn.security.PermissionCodes).YEAR_VIEW)")
    @GetMapping("/{id}")
    public Result<ExamProjectYearAdminVO> detail(@PathVariable @Positive Long id) {
        return Result.ok(examProjectYearService.detail(id));
    }

    @Operation(summary = "创建考试年度", description = "返回字符串ID，避免 JavaScript 丢失雪花ID精度")
    @PreAuthorize("hasAuthority(T(com.certilearn.security.PermissionCodes).YEAR_ADD)")
    @PostMapping
    public Result<String> create(@RequestBody @Valid ExamProjectYearSaveDTO dto) {
        return Result.ok(examProjectYearService.create(dto).toString());
    }

    @Operation(summary = "修改考试年度",
            description = "必填字段须完整提交；description 为 null 或省略时清空。有年度科目时不能换项目")
    @PreAuthorize("hasAuthority(T(com.certilearn.security.PermissionCodes).YEAR_UPDATE)")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable @Positive Long id,
                               @RequestBody @Valid ExamProjectYearSaveDTO dto) {
        examProjectYearService.update(id, dto);
        return Result.ok();
    }

    @Operation(summary = "删除考试年度",
            description = "逻辑删除；存在有效年度科目引用时拒绝。删除后允许新建同项目同年度记录")
    @PreAuthorize("hasAuthority(T(com.certilearn.security.PermissionCodes).YEAR_DELETE)")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable @Positive Long id) {
        examProjectYearService.delete(id);
        return Result.ok();
    }
}
