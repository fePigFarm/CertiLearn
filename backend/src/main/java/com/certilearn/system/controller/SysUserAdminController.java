package com.certilearn.system.controller;

import com.certilearn.common.result.PageResult;
import com.certilearn.common.result.Result;
import com.certilearn.security.JwtAuthentication;
import com.certilearn.system.dto.SysUserQuery;
import com.certilearn.system.dto.SysUserSaveDTO;
import com.certilearn.system.service.SysUserService;
import com.certilearn.system.vo.SysUserAdminVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 后台用户管理接口。
 *
 * <h3>三个特殊规则</h3>
 * <ol>
 *   <li><b>密码可选</b>：新增必填，修改可空（空 = 不改密码）</li>
 *   <li><b>不能删除自己</b>：删掉会立刻失去权限</li>
 *   <li><b>改角色/禁用会清会话</b>：用户下次请求会被踢下线重新登录</li>
 * </ol>
 *
 * <h3>为什么不返回密码哈希</h3>
 * <p>即使是管理端，也没有任何场景需要看到 {@code passwordHash}。
 * 返回它只会增加泄露风险（比如被日志采集、被前端缓存）。</p>
 */
@Tag(name = "系统管理-用户", description = "后台用户的增删改查与角色分配")
@RestController
@RequestMapping("/system/users")
public class SysUserAdminController {

    private final SysUserService userService;

    public SysUserAdminController(SysUserService userService) {
        this.userService = userService;
    }

    /**
     * 分页查询用户列表。
     *
     * <p>每条记录附带 {@code roleIds}（用于编辑回显）和 {@code roleNames}（用于展示）。</p>
     *
     * @param query 查询条件，分页参数有默认值
     * @return 分页结果，不含密码哈希
     */
    @Operation(
            summary = "分页查询用户",
            description = "支持按关键字（账号或昵称）、状态筛选；按 ID 升序")
    @PreAuthorize("hasAuthority('system:user:view')")
    @GetMapping
    public Result<PageResult<SysUserAdminVO>> page(
            @Parameter(description = "查询条件，分页参数有默认值")
            @Valid SysUserQuery query) {
        return Result.ok(userService.page(query));
    }

    /**
     * 查询用户详情。
     *
     * @param id 用户ID
     * @return 用户详情，含已分配角色
     */
    @Operation(summary = "查询用户详情")
    @PreAuthorize("hasAuthority('system:user:view')")
    @GetMapping("/{id}")
    public Result<SysUserAdminVO> detail(
            @Parameter(description = "用户ID", required = true)
            @PathVariable Long id) {
        return Result.ok(userService.detail(id));
    }

    /**
     * 新建用户。
     *
     * <p><b>密码必填</b>——后端会 {@code encode} 后入库。</p>
     *
     * <p>返回字符串 ID 而不是数字：雪花ID 是 19 位 Long，
     * 超出 JavaScript 安全整数范围，前端解析会精度丢失。</p>
     *
     * @param dto 用户信息
     * @return 新建用户的ID（字符串形式）
     */
    @Operation(summary = "新建用户", description = "密码必填；返回字符串ID")
    @PreAuthorize("hasAuthority('system:user:add')")
    @PostMapping
    public Result<String> create(
            @Parameter(description = "用户信息", required = true)
            @RequestBody @Valid SysUserSaveDTO dto) {
        return Result.ok(String.valueOf(userService.create(dto)));
    }

    /**
     * 修改用户。
     *
     * <p>行为约定：</p>
     * <ul>
     *   <li>{@code username} 被忽略——账号不可变</li>
     *   <li>{@code password} 为空表示不修改密码</li>
     *   <li>{@code roleIds} 为 {@code null} 时不动角色</li>
     *   <li><b>角色变化或状态改为 DISABLED 时，清理该用户的会话</b></li>
     * </ul>
     *
     * @param id  用户ID
     * @param dto 用户信息
     */
    @Operation(
            summary = "修改用户",
            description = "账号不可改；密码留空表示不改；角色变化或禁用会清会话")
    @PreAuthorize("hasAuthority('system:user:update')")
    @PutMapping("/{id}")
    public Result<Void> update(
            @Parameter(description = "用户ID", required = true)
            @PathVariable Long id,
            @Parameter(description = "用户信息", required = true)
            @RequestBody @Valid SysUserSaveDTO dto) {
        userService.update(id, dto);
        return Result.ok();
    }

    /**
     * 删除用户（逻辑删除）。
     *
     * <p><b>不能删除当前登录的账号</b>——删掉会立刻失去权限，
     * 而系统里可能没有其他人能恢复。</p>
     *
     * <p>当前操作人从 {@code SecurityContext} 取，不需要前端传。</p>
     *
     * @param id             用户ID
     * @param authentication 当前认证对象，由 Spring 注入
     */
    @Operation(summary = "删除用户", description = "逻辑删除；不能删除自己")
    @PreAuthorize("hasAuthority('system:user:delete')")
    @DeleteMapping("/{id}")
    public Result<Void> delete(
            @Parameter(description = "用户ID", required = true)
            @PathVariable Long id,
            Authentication authentication) {
        JwtAuthentication jwtAuth = (JwtAuthentication) authentication;
        userService.delete(id, jwtAuth.getUserId());
        return Result.ok();
    }

    /**
     * 给用户分配角色（覆盖式）。
     *
     * <p>与 {@code PUT /{id}} 的区别：本接口只动角色，不动用户本身的字段。</p>
     *
     * <p><b>会清理该用户的 Redis 会话</b>——角色变了，权限也变了。</p>
     *
     * <p>请求体形如 {@code {"roleIds": [1, 2]}}，空数组表示清空角色。</p>
     *
     * @param id   用户ID
     * @param body 含 {@code roleIds} 的请求体
     */
    @Operation(summary = "分配角色", description = "覆盖式更新；会清理该用户的会话")
    @PreAuthorize("hasAuthority('system:user:update')")
    @PutMapping("/{id}/roles")
    public Result<Void> assignRoles(
            @Parameter(description = "用户ID", required = true)
            @PathVariable Long id,
            @Parameter(description = "角色ID列表", required = true)
            @RequestBody RoleIdsBody body) {
        userService.assignRoles(id, body.roleIds());
        return Result.ok();
    }

    /**
     * 分配角色的请求体。
     *
     * <p>用 record 而不是 {@code @RequestParam List<Long>}：
     * 角色 ID 可能多个，放在 URL 里不优雅，且前端传数组更自然。</p>
     *
     * @param roleIds 角色ID列表；空数组表示清空
     */
    public record RoleIdsBody(List<Long> roleIds) {
    }

    /**
     * 上传当前登录人的头像。
     *
     * <h3>为什么路径是 {@code /me/avatar} 而不是 {@code /{id}/avatar}</h3>
     * <p>头像只能改自己的。如果路径里带 {@code id}，前端就有能力改别人的头像——
     * 这属于<b>越权</b>。用 {@code me} 让 {@code userId} 从 {@code SecurityContext}
     * 解析，前端<b>无法指定改谁</b>。</p>
     *
     * <h3>为什么不需要 {@code @PreAuthorize}</h3>
     * <p>改自己的头像是任何已登录用户的基本权利，不该要求额外的权限码。
     * 而 {@code SecurityConfig} 里 {@code anyRequest().authenticated()}
     * 已经保证了"必须登录"，未登录的请求到不了这里。</p>
     *
     * <h3>为什么参数用 {@code @RequestPart} 而不是 {@code @RequestParam}</h3>
     * <p>两者在单文件场景下都能工作。{@code @RequestPart} 的语义是
     * "multipart 请求中的一个部分"，能正确处理文件名和 Content-Type；
     * {@code @RequestParam} 在文件场景下会退化成按字段名取值，
     * 对非 ASCII 文件名更容易出问题。</p>
     *
     * @param file           上传的图片，字段名必须是 {@code file}
     * @param authentication 当前认证对象，由 Spring 注入
     * @return 新的头像相对路径，如 {@code avatar/2026/12/xxx.jpg}
     */
    @Operation(
            summary = "上传头像",
            description = "只支持 JPG/PNG/GIF/WEBP，最大 2MB；只能改当前登录人的头像")
    @PostMapping(value = "/me/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<String> uploadAvatar(
            @Parameter(description = "图片文件", required = true)
            @RequestPart("file") MultipartFile file,
            Authentication authentication) {
        JwtAuthentication jwtAuth = (JwtAuthentication) authentication;
        return Result.ok(userService.updateAvatar(jwtAuth.getUserId(), file));
    }
}
