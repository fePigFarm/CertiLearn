package com.certilearn.exam.controller.admin;

import com.certilearn.common.result.PageResult;
import com.certilearn.common.result.Result;
import com.certilearn.exam.dto.ExamYearSubjectQuery;
import com.certilearn.exam.dto.ExamYearSubjectSaveDTO;
import com.certilearn.exam.service.ExamYearSubjectService;
import com.certilearn.exam.vo.admin.ExamYearSubjectAdminVO;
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
 * 管理端年度科目接口 —— <b>教学运营后台</b>（原型 T05）。
 *
 * <p>实际前缀是 {@code /api/exam/year-subjects}，{@code /api} 来自
 * {@code server.servlet.context-path}，这里不要再写。</p>
 *
 * <h3>为什么不用原型里的嵌套路径 {@code /exam/years/{id}/subjects}</h3>
 * <p>原型 T05 的路径是「某个年度下的科目列表」，暗示这是年度的子资源。
 * 但实际使用中有两种查询方式：</p>
 * <ul>
 *   <li>从年度下钻：看某一年度有哪些科目</li>
 *   <li>反向查询：看「建设工程经济」这门课被哪些年度开过</li>
 * </ul>
 *
 * <p>如果固定成嵌套路径，第二种就只能另开一个接口。用平铺路径 +
 * {@code projectYearId}/{@code subjectId} 两个可选筛选条件，一个接口覆盖两种场景。</p>
 *
 * <p>这和年度、科目模块的取舍一致：<b>路径要匹配真实的信息结构，而不是套用固定模板。</b></p>
 *
 * <h3>Controller 的职责边界</h3>
 * <p>只做三件事：收参数、调 Service、包装返回。所有业务规则都在 Service：</p>
 * <ul>
 *   <li>年度和科目是否属于同一项目（跨表校验，数据库表达不了）</li>
 *   <li>同一年的同一门课是否重复</li>
 *   <li>是否被专业方向引用（决定能否删除）</li>
 * </ul>
 *
 * <p>路径组织不等于权限校验。本模块尚未接入登录，数据权限留待 RBAC 阶段。</p>
 */
@Tag(name = "年度科目（管理端）", description = "年度与实际科目的关联维护，对应原型 T05")
@RestController
@RequestMapping("/exam/year-subjects")
public class ExamYearSubjectAdminController {

    private final ExamYearSubjectService examYearSubjectService;

    public ExamYearSubjectAdminController(ExamYearSubjectService examYearSubjectService) {
        this.examYearSubjectService = examYearSubjectService;
    }

    /**
     * 分页查询年度科目。
     *
     * <p>返回结果已包含项目名、考试年度、基础科目名 —— 由一次四表联查取回，
     * 前端无需再补查。</p>
     *
     * <p>注意 {@code isSpecialty} 是 Boolean：传 {@code true} 只要专业科目，
     * {@code false} 只要公共科目，<b>不传</b>表示不限。所以前端不能用
     * "false 等同于不传"的逻辑构造参数。</p>
     */
    @Operation(summary = "分页查询年度科目",
            description = "支持跨年度查询。可按年度下钻、按科目反查、按分类/状态/名称快照筛选；"
                    + "返回结果含项目名、考试年度与基础科目名")
    @PreAuthorize("hasAuthority(T(com.certilearn.security.PermissionCodes).YEAR_SUBJECT_VIEW)")
    @GetMapping
    public Result<PageResult<ExamYearSubjectAdminVO>> page(@Valid ExamYearSubjectQuery query) {
        return Result.ok(examYearSubjectService.page(query));
    }

    @Operation(summary = "查询年度科目详情")
    @PreAuthorize("hasAuthority(T(com.certilearn.security.PermissionCodes).YEAR_SUBJECT_VIEW)")
    @GetMapping("/{id}")
    public Result<ExamYearSubjectAdminVO> detail(@PathVariable @Positive Long id) {
        return Result.ok(examYearSubjectService.detail(id));
    }

    /**
     * 把科目添加到某个年度。
     *
     * <p>返回字符串 ID 而不是数字：雪花 ID 是 19 位长整型，
     * 超过 JavaScript 的安全整数范围，直接返回数字会让前端拿到末几位被篡改的 ID。</p>
     *
     * <p>{@code nameSnapshot} 由前端带入（通常预填科目的当前名称），
     * 用户可以修改 —— 这是"当年单独命名"能力的入口。</p>
     */
    @Operation(summary = "添加科目到年度",
            description = "年度与科目必须属于同一项目；同一年度下不能重复添加同一门课。"
                    + "nameSnapshot 通常预填科目名，允许修改。返回字符串ID")
    @PreAuthorize("hasAuthority(T(com.certilearn.security.PermissionCodes).YEAR_SUBJECT_ADD)")
    @PostMapping
    public Result<String> create(@RequestBody @Valid ExamYearSubjectSaveDTO dto) {
        return Result.ok(examYearSubjectService.create(dto).toString());
    }

    /**
     * 修改年度科目。
     *
     * <p>以路径 {@code id} 为准，请求体里的 id 会被 Service 忽略。</p>
     *
     * <p>允许改名快照、调整排序/分类/说明；若改了 {@code projectYearId}
     * 或 {@code subjectId}，Service 会重新校验同项目与重复关联。</p>
     */
    @Operation(summary = "修改年度科目",
            description = "必填字段须完整提交；description 为 null 或省略时清空。"
                    + "更换年度或科目时会重新校验同项目与重复关联")
    @PreAuthorize("hasAuthority(T(com.certilearn.security.PermissionCodes).YEAR_SUBJECT_UPDATE)")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable @Positive Long id,
                               @RequestBody @Valid ExamYearSubjectSaveDTO dto) {
        examYearSubjectService.update(id, dto);
        return Result.ok();
    }

    /**
     * 从年度中移除科目（逻辑删除）。
     *
     * <p>被专业方向引用时拒绝。运营需要先处理该年度科目下的专业，
     * 再回来删除 —— 不做静默级联，避免误删一片数据。</p>
     *
     * <p>删除后可以重新添加同一门课：唯一索引里的 {@code active_unique}
     * 生成列让已删除的历史不占用组合键。</p>
     */
    @Operation(summary = "从年度移除科目",
            description = "逻辑删除；已被专业方向引用时拒绝。删除后可重新添加同一门课")
    @PreAuthorize("hasAuthority(T(com.certilearn.security.PermissionCodes).YEAR_SUBJECT_DELETE)")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable @Positive Long id) {
        examYearSubjectService.delete(id);
        return Result.ok();
    }
}
