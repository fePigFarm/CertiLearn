package com.certilearn.system.controller;

import com.certilearn.common.result.PageResult;
import com.certilearn.common.result.Result;
import com.certilearn.system.dto.SysRoleQuery;
import com.certilearn.system.dto.SysRoleSaveDTO;
import com.certilearn.system.service.SysRoleService;
import com.certilearn.system.vo.SysRoleAdminVO;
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

import java.util.List;

/**
 * 角色管理接口。
 *
 * <h3>本模块最关键的约束：改权限会清用户的 Redis 会话</h3>
 * <p>权限码存在 Redis 会话里（{@code auth:session:{userId}}），不在 JWT 里。
 * 改了角色权限后，已有会话中的权限码仍是旧的。</p>
 *
 * <p>所以 {@code PUT /{id}} 和 {@code PUT /{id}/permissions} 在权限有变化时，
 * 会清理该角色下所有用户的会话——他们下次请求时得到 401，重新登录后拿到新权限。</p>
 *
 * <p><b>这是「权限立即生效」的唯一实现方式。</b>JWT 无法作废，
 * 能作废的只有服务端的会话记录。</p>
 */
@Tag(name = "系统管理-角色", description = "角色的增删改查与权限分配")
@RestController
@RequestMapping("/system/roles")
public class SysRoleAdminController {

    private final SysRoleService roleService;

    public SysRoleAdminController(SysRoleService roleService) {
        this.roleService = roleService;
    }

    /**
     * 分页查询角色列表。
     *
     * <p>每条记录附带 {@code permissionIds}（用于编辑回显）和
     * {@code userCount}（用于删除前提示）。</p>
     *
     * @param query 查询条件，分页参数有默认值
     * @return 分页结果
     */
    @Operation(
            summary = "分页查询角色",
            description = "支持按关键字（名称或编码）、状态筛选；按 ID 升序")
    @PreAuthorize("hasAuthority('system:role:view')")
    @GetMapping
    public Result<PageResult<SysRoleAdminVO>> page(
            @Parameter(description = "查询条件，分页参数有默认值")
            @Valid SysRoleQuery query) {
        return Result.ok(roleService.page(query));
    }

    /**
     * 查询全部启用角色（不分页）。
     *
     * <p>用于用户管理页的角色多选框。角色数量通常不多，一次拉全量更简单。</p>
     *
     * <p>只返回 {@code status = ENABLED} 的角色——停用的角色不应分配给新用户。</p>
     *
     * @return 启用角色列表
     */
    @Operation(summary = "查询全部启用角色", description = "供角色多选框使用，不分页")
    @PreAuthorize("hasAuthority('system:role:view')")
    @GetMapping("/all")
    public Result<List<SysRoleAdminVO>> listAll() {
        return Result.ok(roleService.listAll());
    }

    /**
     * 查询角色详情。
     *
     * @param id 角色ID
     * @return 角色详情
     */
    @Operation(summary = "查询角色详情")
    @PreAuthorize("hasAuthority('system:role:view')")
    @GetMapping("/{id}")
    public Result<SysRoleAdminVO> detail(
            @Parameter(description = "角色ID", required = true)
            @PathVariable Long id) {
        return Result.ok(roleService.detail(id));
    }

    /**
     * 新建角色。
     *
     * <p>同时写入 {@code sys_role} 和 {@code sys_role_permission}，在一个事务里完成。</p>
     *
     * <p><b>为什么返回 {@code Result<String>} 而不是 {@code Result<Long>}</b>：
     * 雪花ID 是 19 位 Long，超出 JavaScript 安全整数范围（2^53）。
     * 直接返回数字时，前端解析会精度丢失（末几位变 0），
     * 之后用这个 ID 查详情会 404。所以统一转成字符串返回。</p>
     *
     * <p>这与项目里其他 Controller 的约定一致
     * （{@code ExamSubjectAdminController} 等都用 {@code Result<String>}）。</p>
     *
     * @param dto 角色信息
     * @return 新建角色的ID（字符串形式）
     */
    @Operation(summary = "新建角色", description = "编码需唯一；可同时指定权限；返回字符串ID")
    @PreAuthorize("hasAuthority('system:role:add')")
    @PostMapping
    public Result<String> create(
            @Parameter(description = "角色信息", required = true)
            @RequestBody @Valid SysRoleSaveDTO dto) {
        return Result.ok(String.valueOf(roleService.create(dto)));
    }

    /**
     * 修改角色。
     *
     * <p>行为约定：</p>
     * <ul>
     *   <li>{@code code} 被忽略——编码创建后不可变</li>
     *   <li>{@code permissionIds} 为 {@code null} 时不动权限；为数组时覆盖式更新</li>
     *   <li><b>权限有变化时清理该角色下所有用户的 Redis 会话</b></li>
     * </ul>
     *
     * <p><b>以路径上的 {@code id} 为准</b>：即使请求体里塞了别的 id 也会被忽略，
     * 防止越权修改其他角色。</p>
     *
     * @param id  角色ID
     * @param dto 角色信息
     */
    @Operation(summary = "修改角色", description = "路径 id 优先；code 不可改；权限变化会清用户会话")
    @PreAuthorize("hasAuthority('system:role:update')")
    @PutMapping("/{id}")
    public Result<Void> update(
            @Parameter(description = "角色ID", required = true)
            @PathVariable Long id,
            @Parameter(description = "角色信息", required = true)
            @RequestBody @Valid SysRoleSaveDTO dto) {
        roleService.update(id, dto);
        return Result.ok();
    }

    /**
     * 删除角色（逻辑删除）。
     *
     * <p><b>角色下有用户时会被拒绝（409）</b>，提示先解除关联。
     * 直接删会让这些用户静默失去权限，而管理员不知道受影响的是谁。</p>
     *
     * @param id 角色ID
     */
    @Operation(summary = "删除角色", description = "逻辑删除；有用户使用时拒绝")
    @PreAuthorize("hasAuthority('system:role:delete')")
    @DeleteMapping("/{id}")
    public Result<Void> delete(
            @Parameter(description = "角色ID", required = true)
            @PathVariable Long id) {
        roleService.delete(id);
        return Result.ok();
    }

    /**
     * 给角色分配权限（覆盖式）。
     *
     * <p>与 {@code PUT /{id}} 的区别：本接口只动权限，不动角色本身的字段。
     * 前端「分配权限」弹窗用这个，避免误改名称。</p>
     *
     * <p><b>会清理该角色下所有用户的 Redis 会话。</b></p>
     *
     * <p>请求体形如 {@code {"permissionIds": [1, 2, 3]}}，空数组表示清空权限。</p>
     *
     * @param id  角色ID
     * @param body 含 {@code permissionIds} 的请求体
     */
    @Operation(summary = "分配权限", description = "覆盖式更新；会清理相关用户的会话")
    @PreAuthorize("hasAuthority('system:role:update')")
    @PutMapping("/{id}/permissions")
    public Result<Void> assignPermissions(
            @Parameter(description = "角色ID", required = true)
            @PathVariable Long id,
            @Parameter(description = "权限ID列表", required = true)
            @RequestBody PermissionIdsBody body) {
        roleService.assignPermissions(id, body.permissionIds());
        return Result.ok();
    }

    /**
     * 分配权限的请求体。
     *
     * <p>用 record 而不是 {@code @RequestParam List<Long>}：</p>
     * <ul>
     *   <li>权限 ID 可能有几十个，放在 URL 里会超长</li>
     *   <li>前端传数组更自然：{@code {"permissionIds": [1,2,3]}}</li>
     * </ul>
     *
     * @param permissionIds 权限ID列表；空数组表示清空
     */
    public record PermissionIdsBody(List<Long> permissionIds) {
    }
}
