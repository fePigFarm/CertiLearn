package com.certilearn.system.controller;

import com.certilearn.common.result.PageResult;
import com.certilearn.common.result.Result;
import com.certilearn.system.vo.SysPermissionAdminVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 权限管理接口。
 *
 * <h3>当前状态：仅查询路由 + 假数据</h3>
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
 * <p>所以权限应该是「随代码发布而变更」的只读数据。管理界面只用来
 * <b>查看有哪些权限、把它们授给角色</b>。</p>
 */
@Tag(name = "系统管理-权限", description = "权限列表查询（只读）")
@RestController
@RequestMapping("/system/permissions")
public class SysPermissionAdminController {

    /**
     * 分页查询权限列表。
     *
     * <p>TODO 待实现：注入 {@code SysPermissionService}，调用 {@code page(query)}。
     * 每个权限要带 {@code roleCount}（被多少角色使用）。</p>
     *
     * @param pageNum  页码
     * @param pageSize 每页条数，默认 200（便于一次拉全量）
     * @param keyword  关键字，匹配权限名称或编码
     * @param type     类型筛选：MENU / BUTTON / API
     */
    @Operation(summary = "分页查询权限", description = "当前返回假数据")
    @GetMapping
    public Result<PageResult<SysPermissionAdminVO>> page(
            @RequestParam(defaultValue = "1") Long pageNum,
            @RequestParam(defaultValue = "200") Long pageSize,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String type) {
        // TODO 后端待实现
        return Result.ok(PageResult.of(mockPermissions(), 20, pageNum, pageSize));
    }

    /**
     * 查询权限详情。
     *
     * <p>TODO 待实现：调用 {@code service.detail(id)}。</p>
     */
    @Operation(summary = "查询权限详情", description = "当前返回假数据")
    @GetMapping("/{id}")
    public Result<SysPermissionAdminVO> detail(@PathVariable Long id) {
        // TODO 后端待实现
        SysPermissionAdminVO vo = mockPermissions().get(0);
        vo.setId(id);
        return Result.ok(vo);
    }

    /**
     * 构造假数据。取真实种子数据里的前几个权限，字段值与库中一致。
     */
    private List<SysPermissionAdminVO> mockPermissions() {
        return List.of(
                permission(1L, "查看考试项目", "exam:project:view", "/exam/projects", 10),
                permission(2L, "新增考试项目", "exam:project:add", "/exam/projects", 11),
                permission(3L, "修改考试项目", "exam:project:update", "/exam/projects", 12),
                permission(4L, "删除考试项目", "exam:project:delete", "/exam/projects", 13),
                permission(5L, "查看考试科目", "exam:subject:view", "/exam/subjects", 20));
    }

    private SysPermissionAdminVO permission(Long id, String name, String code, String path, int sort) {
        SysPermissionAdminVO vo = new SysPermissionAdminVO();
        vo.setId(id);
        vo.setParentId(null);
        vo.setName(name);
        vo.setCode(code);
        vo.setType("API");
        vo.setPath(path);
        vo.setSort(sort);
        vo.setStatus("ENABLED");
        vo.setRoleCount(1L);
        return vo;
    }
}
