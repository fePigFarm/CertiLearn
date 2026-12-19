package com.certilearn.system.controller;

import com.certilearn.common.result.PageResult;
import com.certilearn.common.result.Result;
import com.certilearn.system.dto.SysPermissionQuery;
import com.certilearn.system.service.SysPermissionService;
import com.certilearn.system.vo.SysPermissionAdminVO;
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
 * 权限管理接口。
 *
 * <h3>为什么权限只提供查询，不提供增删改</h3>
 * <p>权限码（如 {@code exam:project:add}）是<b>开发时写在代码里的</b>：</p>
 * <pre>
 * &#64;PreAuthorize("hasAuthority('exam:project:add')")
 * </pre>
 *
 * <p>如果运营在界面上改了这个编码，代码里的注解不会跟着变，
 * 结果是「数据库里有这个权限，但没有任何接口使用它」——
 * 表面上看权限还在，实际已失效。</p>
 *
 * <p>反过来，删掉某个权限会让所有使用该权限码的接口返回 403。</p>
 *
 * <p>所以权限应该是「随代码发布而变更」的只读数据。管理界面只用来
 * <b>查看有哪些权限、把它们授给角色</b>（后者在角色模块实现）。</p>
 */
@Tag(name = "系统管理-权限", description = "权限列表查询（只读）")
@RestController
@RequestMapping("/system/permissions")
public class SysPermissionAdminController {

    private final SysPermissionService permissionService;

    public SysPermissionAdminController(SysPermissionService permissionService) {
        this.permissionService = permissionService;
    }

    /**
     * 分页查询权限列表。
     *
     * <p>查询条件通过 query string 传递，因此 {@link SysPermissionQuery} 不加
     * {@code @RequestBody}，Spring 会按字段名逐项绑定。</p>
     *
     * <p>{@code @Valid} 触发 DTO 上的分页参数校验（如 {@code pageSize <= 200}）。</p>
     *
     * @param query 查询条件，分页参数有默认值
     * @return 分页结果，每条含 {@code roleCount}
     */
    @Operation(
            summary = "分页查询权限",
            description = "支持按关键字（名称或编码）、类型筛选；按排序值升序")
    @PreAuthorize("hasAuthority('system:permission:view')")
    @GetMapping
    public Result<PageResult<SysPermissionAdminVO>> page(
            @Parameter(description = "查询条件，分页参数有默认值")
            @Valid SysPermissionQuery query) {
        return Result.ok(permissionService.page(query));
    }

    /**
     * 按主键查询权限详情。
     *
     * @param id 权限ID
     * @return 权限详情，含 {@code roleCount}
     */
    @Operation(summary = "查询权限详情")
    @PreAuthorize("hasAuthority('system:permission:view')")
    @GetMapping("/{id}")
    public Result<SysPermissionAdminVO> detail(
            @Parameter(description = "权限ID", required = true)
            @PathVariable Long id) {
        return Result.ok(permissionService.detail(id));
    }
}
