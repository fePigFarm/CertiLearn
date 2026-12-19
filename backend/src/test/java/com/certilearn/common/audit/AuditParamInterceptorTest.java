package com.certilearn.common.audit;

import com.certilearn.security.JwtAuthentication;
import com.certilearn.system.mapper.SysRolePermissionMapper;
import com.certilearn.system.mapper.SysUserRoleMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * {@link AuditParamInterceptor} 的验证——手写 SQL 的审计字段注入。
 *
 * <h3>验证什么</h3>
 * <ol>
 *   <li>登录状态下通过 {@code @Insert} 写关联表 → {@code created_by} 被自动注入</li>
 *   <li>未登录状态下 → {@code created_by} 为 {@code null}，不报错</li>
 * </ol>
 *
 * <h3>为什么这两个 Mapper 需要单独测</h3>
 * <p>它们不继承 {@code BaseMapper}，走的是手写 {@code @Insert}，
 * {@code AuditMetaObjectHandler} 对它们无效。必须由
 * {@code AuditParamInterceptor} 处理。</p>
 */
@SpringBootTest
@Transactional
class AuditParamInterceptorTest {

    @Autowired
    private SysUserRoleMapper userRoleMapper;

    @Autowired
    private SysRolePermissionMapper rolePermissionMapper;

    @Autowired
    private JdbcTemplate jdbc;

    private static final Long TEST_USER_ID = 888L;

    @AfterEach
    void cleanup() {
        SecurityContextHolder.clearContext();
    }

    /** 模拟已登录 */
    private void loginAs(Long userId) {
        JwtAuthentication auth = new JwtAuthentication(
                userId, "test-jti", List.of("system:role:update"));
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @Test
    @DisplayName("登录状态下写 sys_user_role，created_by 应被注入")
    void 用户角色关联应填充创建人() {
        loginAs(TEST_USER_ID);

        // 用一个不存在的用户ID，避免和真实数据冲突
        Long userId = 999001L;
        Long roleId = 1L;
        Long linkId = 999001L;

        // 调用方只传三个参数，created_by 由拦截器注入
        userRoleMapper.insert(linkId, userId, roleId);

        Long createdBy = jdbc.queryForObject(
                "SELECT created_by FROM sys_user_role WHERE id = ?", Long.class, linkId);

        assertEquals(TEST_USER_ID, createdBy,
                "created_by 应由 AuditParamInterceptor 注入");
    }

    @Test
    @DisplayName("登录状态下写 sys_role_permission，created_by 应被注入")
    void 角色权限关联应填充创建人() {
        loginAs(TEST_USER_ID);

        // 用一个不存在的 permission_id，避免和种子数据 (role_id=1, permission_id=1) 冲突
        Long roleId = 1L;
        Long permissionId = 999999L;
        Long linkId = 999002L;

        rolePermissionMapper.insert(linkId, roleId, permissionId);

        Long createdBy = jdbc.queryForObject(
                "SELECT created_by FROM sys_role_permission WHERE id = ?", Long.class, linkId);

        assertEquals(TEST_USER_ID, createdBy,
                "created_by 应由 AuditParamInterceptor 注入");
    }

    @Test
    @DisplayName("未登录时写关联表，created_by 应为 null 且不报错")
    void 未登录应留空() {
        SecurityContextHolder.clearContext();

        Long linkId = 999003L;
        // 不抛异常是关键——初始化脚本、数据迁移都可能没有登录态
        userRoleMapper.insert(linkId, 999002L, 1L);

        Long createdBy = jdbc.queryForObject(
                "SELECT created_by FROM sys_user_role WHERE id = ?", Long.class, linkId);

        assertNull(createdBy, "未登录时 created_by 应为 null");
    }

    @Test
    @DisplayName("拦截器不影响 DELETE（关联表的 delete 不需要审计）")
    void 删除不受影响() {
        loginAs(TEST_USER_ID);

        // 先插一条
        Long userId = 999004L;
        userRoleMapper.insert(999004L, userId, 1L);
        assertEquals(1, userRoleMapper.selectRoleIdsByUserId(userId).size());

        // 删除应该正常执行，不被拦截器干扰
        userRoleMapper.deleteByUserId(userId);
        assertEquals(0, userRoleMapper.selectRoleIdsByUserId(userId).size());
    }
}
