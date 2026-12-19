package com.certilearn.system.controller;

import com.certilearn.common.result.PageResult;
import com.certilearn.common.result.Result;
import com.certilearn.system.vo.SysUserAdminVO;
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
 * 后台用户管理接口。
 *
 * <h3>当前状态：仅路由骨架 + 假数据</h3>
 * <p>本类的目的是<b>先锁定接口契约</b>，让前端可以独立开发界面。
 * 所有方法返回的是硬编码的假数据，<b>没有任何真实的数据库操作</b>。</p>
 *
 * <p>后续实现时只需：</p>
 * <ol>
 *   <li>补 {@code SysUserQuery} / {@code SysUserSaveDTO}</li>
 *   <li>补 {@code SysUserService} 及其实现</li>
 *   <li>把方法体里的 {@code mockXxx()} 换成 {@code service.xxx()}</li>
 * </ol>
 * <p><b>接口签名不变</b>，前端不需要任何改动。</p>
 *
 * <h3>为什么假数据也要返回真实的 VO 类型</h3>
 * <p>前端按 VO 结构写代码（字段名、类型、是否可空）。如果这里返回 {@code null} 或
 * 随便一个 Map，前端无法验证自己的实现是否正确，等后端补完才发现字段名对不上。</p>
 */
@Tag(name = "系统管理-用户", description = "后台用户的增删改查与角色分配")
@RestController
@RequestMapping("/system/users")
public class SysUserAdminController {

    /**
     * 分页查询用户列表。
     *
     * <p>TODO 待实现：注入 {@code SysUserService}，调用 {@code page(query)}。</p>
     *
     * @param pageNum  页码
     * @param pageSize 每页条数
     * @param keyword  关键字，匹配账号或昵称
     * @param status   状态筛选
     * @return 分页结果
     */
    @Operation(summary = "分页查询用户", description = "当前返回假数据")
    @GetMapping
    public Result<PageResult<SysUserAdminVO>> page(
            @RequestParam(defaultValue = "1") Long pageNum,
            @RequestParam(defaultValue = "10") Long pageSize,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status) {
        // TODO 后端待实现
        return Result.ok(PageResult.of(mockUsers(), 2, pageNum, pageSize));
    }

    /**
     * 查询用户详情。
     *
     * <p>TODO 待实现：注入 {@code SysUserService}，调用 {@code detail(id)}。</p>
     *
     * @param id 用户ID
     * @return 用户详情
     */
    @Operation(summary = "查询用户详情", description = "当前返回假数据")
    @GetMapping("/{id}")
    public Result<SysUserAdminVO> detail(@PathVariable Long id) {
        // TODO 后端待实现
        SysUserAdminVO vo = mockUsers().get(0);
        vo.setId(id);
        return Result.ok(vo);
    }

    /**
     * 新建用户。
     *
     * <p>TODO 待实现：接收 {@code SysUserSaveDTO}，调用 {@code service.create(dto)}。
     * 注意新增时密码必填，需 {@code passwordEncoder.encode()} 后入库。</p>
     *
     * @return 新建用户的ID
     */
    @Operation(summary = "新建用户", description = "当前返回假ID")
    @PostMapping
    public Result<Long> create() {
        // TODO 后端待实现：参数应改为 @RequestBody @Valid SysUserSaveDTO dto
        return Result.ok(1L);
    }

    /**
     * 修改用户。
     *
     * <p>TODO 待实现：以路径 id 为准，调用 {@code service.update(id, dto)}。
     * 密码为空表示不修改。</p>
     */
    @Operation(summary = "修改用户", description = "当前为空实现")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id) {
        // TODO 后端待实现：参数应改为 @RequestBody @Valid SysUserSaveDTO dto
        return Result.ok();
    }

    /**
     * 删除用户（逻辑删除）。
     *
     * <p>TODO 待实现：调用 {@code service.delete(id)}。
     * 注意删除后应同时清理该用户的 Redis 会话。</p>
     */
    @Operation(summary = "删除用户", description = "当前为空实现")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        // TODO 后端待实现
        return Result.ok();
    }

    /**
     * 给用户分配角色。
     *
     * <p>TODO 待实现：覆盖式更新 {@code sys_user_role}，并清理该用户会话
     * （权限变了，旧会话里的权限码已失效）。</p>
     *
     * @param id      用户ID
     * @param roleIds 角色ID列表
     */
    @Operation(summary = "分配角色", description = "当前为空实现")
    @PutMapping("/{id}/roles")
    public Result<Void> assignRoles(@PathVariable Long id,
                                    @RequestParam List<Long> roleIds) {
        // TODO 后端待实现：参数应改为 @RequestBody
        return Result.ok();
    }

    /**
     * 构造假数据。
     *
     * <p>字段值与真实数据保持一致的类型和格式，便于前端验证展示逻辑。</p>
     */
    private List<SysUserAdminVO> mockUsers() {
        SysUserAdminVO admin = new SysUserAdminVO();
        admin.setId(1L);
        admin.setUsername("admin");
        admin.setNickname("超级管理员");
        admin.setPhone("13800000001");
        admin.setEmail("admin@certilearn.com");
        admin.setStatus("ENABLED");
        admin.setLastLoginAt(LocalDateTime.now().minusHours(2));
        admin.setCreatedAt(LocalDateTime.now().minusDays(30));
        admin.setRoleIds(List.of(1L));
        admin.setRoleNames(List.of("超级管理员"));

        SysUserAdminVO operator = new SysUserAdminVO();
        operator.setId(2L);
        operator.setUsername("operator");
        operator.setNickname("运营专员");
        operator.setPhone("13800000002");
        operator.setEmail("operator@certilearn.com");
        operator.setStatus("ENABLED");
        operator.setLastLoginAt(LocalDateTime.now().minusDays(1));
        operator.setCreatedAt(LocalDateTime.now().minusDays(15));
        operator.setRoleIds(List.of(2L));
        operator.setRoleNames(List.of("运营"));

        return List.of(admin, operator);
    }
}
