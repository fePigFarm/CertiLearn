package com.certilearn.system.controller;

import com.certilearn.common.result.PageResult;
import com.certilearn.common.result.Result;
import com.certilearn.system.vo.SysRoleAdminVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 角色管理接口。
 *
 * <h3>当前状态：仅路由骨架 + 假数据</h3>
 * <p>与 {@link SysUserAdminController} 相同，本类只锁定契约，不实现业务。</p>
 *
 * <h3>实现时最关键的一点：改权限必须清会话</h3>
 * <p>权限码存在 Redis 会话里，不在 JWT 里。改了 {@code sys_role_permission}
 * 之后，已有会话中的权限码仍是旧的。</p>
 *
 * <p>所以 {@code update} 和 {@code assignPermissions} 必须：</p>
 * <pre>
 * ① 更新数据库
 * ② 查出该角色下所有 userId（sys_user_role）
 * ③ 逐个删除 Redis 会话 auth:session:{userId}
 * ④ 这些用户下次请求 → 401 → 重新登录 → 拿到新权限
 * </pre>
 *
 * <p>漏掉第 ③ 步的后果：用户继续用旧权限操作，最长持续 2 小时（会话 TTL）。</p>
 */
@Tag(name = "系统管理-角色", description = "角色的增删改查与权限分配")
@RestController
@RequestMapping("/system/roles")
public class SysRoleAdminController {

    /**
     * 分页查询角色列表。
     *
     * <p>TODO 待实现：注入 {@code SysRoleService}，调用 {@code page(query)}。</p>
     */
    @Operation(summary = "分页查询角色", description = "当前返回假数据")
    @GetMapping
    public Result<PageResult<SysRoleAdminVO>> page(
            @RequestParam(defaultValue = "1") Long pageNum,
            @RequestParam(defaultValue = "10") Long pageSize,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status) {
        // TODO 后端待实现
        return Result.ok(PageResult.of(mockRoles(), 2, pageNum, pageSize));
    }

    /**
     * 查询全部启用角色（不分页）。
     *
     * <p>用于用户管理页的角色多选框。角色数量通常不多，一次拉全量更简单。</p>
     *
     * <p>TODO 待实现：调用 {@code service.listAll()}，只返回 status = ENABLED 的。</p>
     */
    @Operation(summary = "查询全部启用角色", description = "当前返回假数据")
    @GetMapping("/all")
    public Result<List<SysRoleAdminVO>> listAll() {
        // TODO 后端待实现
        return Result.ok(mockRoles());
    }

    /**
     * 查询角色详情。
     *
     * <p>TODO 待实现：调用 {@code service.detail(id)}。</p>
     */
    @Operation(summary = "查询角色详情", description = "当前返回假数据")
    @GetMapping("/{id}")
    public Result<SysRoleAdminVO> detail(@PathVariable Long id) {
        // TODO 后端待实现
        SysRoleAdminVO vo = mockRoles().get(0);
        vo.setId(id);
        return Result.ok(vo);
    }

    /**
     * 新建角色。
     *
     * <p>TODO 待实现：接收 {@code SysRoleSaveDTO}，调用 {@code service.create(dto)}。
     * 需校验 {@code code} 唯一（数据库有 uk_code 兜底）。</p>
     */
    @Operation(summary = "新建角色", description = "当前返回假ID")
    @PostMapping
    public Result<Long> create() {
        // TODO 后端待实现：参数应改为 @RequestBody @Valid SysRoleSaveDTO dto
        return Result.ok(1L);
    }

    /**
     * 修改角色。
     *
     * <p>TODO 待实现：调用 {@code service.update(id, dto)}。
     * <b>若权限有变化，必须清理该角色下所有用户的 Redis 会话。</b></p>
     */
    @Operation(summary = "修改角色", description = "当前为空实现")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id) {
        // TODO 后端待实现：参数应改为 @RequestBody @Valid SysRoleSaveDTO dto
        return Result.ok();
    }

    /**
     * 删除角色（逻辑删除）。
     *
     * <p>TODO 待实现：删除前检查 {@code sys_user_role} 是否还有关联，
     * 有则拒绝（409），避免用户莫名其妙失去权限。</p>
     */
    @Operation(summary = "删除角色", description = "当前为空实现")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        // TODO 后端待实现
        return Result.ok();
    }

    /**
     * 给角色分配权限。
     *
     * <p>TODO 待实现：覆盖式更新 {@code sys_role_permission}，
     * <b>然后清理该角色下所有用户的会话</b>。</p>
     *
     * @param id            角色ID
     * @param permissionIds 权限ID列表
     */
    @Operation(summary = "分配权限", description = "当前为空实现")
    @PutMapping("/{id}/permissions")
    public Result<Void> assignPermissions(@PathVariable Long id,
                                          @RequestParam List<Long> permissionIds) {
        // TODO 后端待实现：参数应改为 @RequestBody
        return Result.ok();
    }

    /** 构造假数据 */
    private List<SysRoleAdminVO> mockRoles() {
        SysRoleAdminVO admin = new SysRoleAdminVO();
        admin.setId(1L);
        admin.setName("超级管理员");
        admin.setCode("ROLE_ADMIN");
        admin.setDescription("拥有系统全部权限");
        admin.setStatus("ENABLED");
        admin.setCreatedAt(LocalDateTime.now().minusDays(30));
        admin.setPermissionIds(List.of(1L, 2L, 3L, 4L, 5L));
        admin.setUserCount(1L);

        SysRoleAdminVO operator = new SysRoleAdminVO();
        operator.setId(2L);
        operator.setName("运营");
        operator.setCode("ROLE_OPERATOR");
        operator.setDescription("只能查看考试体系，不能增删改");
        operator.setStatus("ENABLED");
        operator.setCreatedAt(LocalDateTime.now().minusDays(10));
        operator.setPermissionIds(List.of(1L, 5L));
        operator.setUserCount(1L);

        return List.of(admin, operator);
    }
}
