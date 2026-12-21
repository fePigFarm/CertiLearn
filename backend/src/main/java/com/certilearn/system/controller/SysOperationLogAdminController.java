package com.certilearn.system.controller;

import com.certilearn.common.result.PageResult;
import com.certilearn.common.result.Result;
import com.certilearn.system.dto.SysOperationLogQuery;
import com.certilearn.system.service.SysOperationLogService;
import com.certilearn.system.vo.SysOperationLogVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 操作日志查询接口。
 *
 * <h3>为什么只有 GET，没有 POST/PUT/DELETE</h3>
 * <p>操作日志是审计数据，<b>只由 AOP 切面自动写入</b>，不由人工创建；
 * 写入后不可修改、不可删除——能改的审计记录就没有证据价值。</p>
 *
 * <p>所以这里只暴露两个查询接口。清理历史数据由独立归档脚本负责，
 * 不通过 HTTP 接口，避免误操作和权限扩散。</p>
 *
 * <h3>权限码</h3>
 * <p>两个接口共用 {@code system:operation-log:view}。
 * 不区分 view / detail 的原因：能看列表就必然能看详情，
 * 详情只是列表某一行展开，拆成两个权限码没有实际意义。</p>
 */
@Tag(name = "系统管理-操作日志", description = "操作日志查询（只读）")
@RestController
@RequestMapping("/system/operation-logs")
public class SysOperationLogAdminController {

    private final SysOperationLogService operationLogService;

    public SysOperationLogAdminController(SysOperationLogService operationLogService) {
        this.operationLogService = operationLogService;
    }

    /**
     * 分页查询操作日志。
     *
     * <p>查询条件通过 query string 传递，因此 {@link SysOperationLogQuery} 不加
     * {@code @RequestBody}，Spring 会按字段名逐项绑定。</p>
     *
     * <p><b>不传时间范围时会全表扫描</b>，前端界面应默认带上「最近 7 天」。</p>
     *
     * @param query 查询条件，分页参数有默认值
     * @return 分页结果，<b>不含</b> requestParams 和 userAgent
     */
    @Operation(
            summary = "分页查询操作日志",
            description = "支持按关键字（操作描述/操作人）、模块、类型、结果、时间范围筛选；按时间倒序")
    @PreAuthorize("hasAuthority('system:operation-log:view')")
    @GetMapping
    public Result<PageResult<SysOperationLogVO>> page(
            @Parameter(description = "查询条件，分页参数有默认值")
            @Valid SysOperationLogQuery query) {
        return Result.ok(operationLogService.page(query));
    }

    /**
     * 查询单条详情。
     *
     * <p>比列表多返回 {@code requestParams}（已脱敏的请求参数）和 {@code userAgent}。</p>
     *
     * @param id 日志ID
     * @return 详情
     */
    @Operation(summary = "查询操作日志详情", description = "比列表多返回请求参数和 UA")
    @PreAuthorize("hasAuthority('system:operation-log:view')")
    @GetMapping("/{id}")
    public Result<SysOperationLogVO> detail(
            @Parameter(description = "日志ID", required = true)
            @PathVariable Long id) {
        return Result.ok(operationLogService.detail(id));
    }
}
