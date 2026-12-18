package com.certilearn.exam.controller.admin;

import com.certilearn.common.result.PageResult;
import com.certilearn.common.result.Result;
import com.certilearn.exam.dto.ExamSpecialtyQuery;
import com.certilearn.exam.dto.ExamSpecialtySaveDTO;
import com.certilearn.exam.service.ExamSpecialtyService;
import com.certilearn.exam.vo.admin.ExamSpecialtyAdminVO;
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
 * 管理端专业方向接口 —— <b>教学运营后台</b>（原型 T06）。
 *
 * <p>实际前缀是 {@code /api/exam/specialties}，{@code /api} 来自
 * {@code server.servlet.context-path}，这里不要再写。</p>
 *
 * <h3>为什么用平铺路径而不是 {@code /exam/year-subjects/{id}/specialties}</h3>
 * <p>和年度科目的取舍一致：<b>前端路由与页面层级不应约束后端接口设计。</b></p>
 *
 * <ul>
 *   <li>从年度科目下钻：{@code ?yearSubjectId=xxx}</li>
 *   <li>跨科目查同名专业：{@code ?keyword=建筑工程}（会返回多个科目下的「建筑工程」）</li>
 * </ul>
 *
 * <p>如果固定成嵌套路径，第二种查询无处安放。所以 {@code yearSubjectId}
 * 只是一个普通筛选条件，和 {@code status}、{@code keyword} 地位相同。</p>
 *
 * <h3>Controller 的职责边界</h3>
 * <p>只做三件事：收参数、调 Service、包装返回。业务规则都在 Service，其中最关键的
 * 一条是「只能挂在专业科目下」—— 前端虽然会过滤下拉候选，但那只为方便，
 * <b>不能当作校验</b>，直接调接口就能绕过。</p>
 */
@Tag(name = "专业方向（管理端）", description = "专业科目下的方向维护，对应原型 T06")
@RestController
@RequestMapping("/exam/specialties")
public class ExamSpecialtyAdminController {

    private final ExamSpecialtyService examSpecialtyService;

    public ExamSpecialtyAdminController(ExamSpecialtyService examSpecialtyService) {
        this.examSpecialtyService = examSpecialtyService;
    }

    /**
     * 分页查询专业方向。
     *
     * <p>返回结果已包含父级信息（年度科目名、项目名、考试年度），
     * 前端无需再补查。</p>
     */
    @Operation(summary = "分页查询专业方向",
            description = "支持跨科目查询。可按年度科目下钻、按名称或编码搜索、按状态筛选；"
                    + "返回结果含父级科目、项目与年度")
    @PreAuthorize("hasAuthority(T(com.certilearn.security.PermissionCodes).SPECIALTY_VIEW)")
    @GetMapping
    public Result<PageResult<ExamSpecialtyAdminVO>> page(@Valid ExamSpecialtyQuery query) {
        return Result.ok(examSpecialtyService.page(query));
    }

    @Operation(summary = "查询专业方向详情")
    @PreAuthorize("hasAuthority(T(com.certilearn.security.PermissionCodes).SPECIALTY_VIEW)")
    @GetMapping("/{id}")
    public Result<ExamSpecialtyAdminVO> detail(@PathVariable @Positive Long id) {
        return Result.ok(examSpecialtyService.detail(id));
    }

    /**
     * 在某个专业科目下添加专业方向。
     *
     * <p>返回字符串 ID 而不是数字：雪花 ID 是 19 位长整型，
     * 超过 JavaScript 的安全整数范围，直接返回数字会让前端拿到末几位被篡改的 ID。</p>
     */
    @Operation(summary = "新增专业方向",
            description = "只能挂在「专业科目」下，挂到公共科目会被拒绝；"
                    + "同一科目下专业编码不能重复。返回字符串ID")
    @PreAuthorize("hasAuthority(T(com.certilearn.security.PermissionCodes).SPECIALTY_ADD)")
    @PostMapping
    public Result<String> create(@RequestBody @Valid ExamSpecialtySaveDTO dto) {
        return Result.ok(examSpecialtyService.create(dto).toString());
    }

    /**
     * 修改专业方向。
     *
     * <p>以路径 {@code id} 为准，请求体里的 id 会被 Service 忽略。</p>
     */
    @Operation(summary = "修改专业方向",
            description = "必填字段须完整提交。若更换所属年度科目，会重新校验其是否为专业科目")
    @PreAuthorize("hasAuthority(T(com.certilearn.security.PermissionCodes).SPECIALTY_UPDATE)")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable @Positive Long id,
                               @RequestBody @Valid ExamSpecialtySaveDTO dto) {
        examSpecialtyService.update(id, dto);
        return Result.ok();
    }

    /**
     * 删除专业方向（逻辑删除）。
     *
     * <p>专业是叶子节点，没有下游表引用它，所以删除不会被业务规则拒绝
     * （这与年度、科目、年度科目三个模块不同）。删除后可以重新添加
     * 同编码的专业 —— {@code active_unique} 生成列让已删除的历史不占用组合键。</p>
     */
    @Operation(summary = "删除专业方向",
            description = "逻辑删除。专业无下游引用，删除后允许重新添加同编码专业")
    @PreAuthorize("hasAuthority(T(com.certilearn.security.PermissionCodes).SPECIALTY_DELETE)")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable @Positive Long id) {
        examSpecialtyService.delete(id);
        return Result.ok();
    }
}
