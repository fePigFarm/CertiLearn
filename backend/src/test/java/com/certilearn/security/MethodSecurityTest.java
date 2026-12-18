package com.certilearn.security;

import com.certilearn.common.result.ResultCode;
import com.certilearn.exam.dto.ExamProjectSaveDTO;
import com.certilearn.system.dto.LoginDTO;
import com.certilearn.system.service.AuthService;
import com.certilearn.system.vo.LoginVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 方法级鉴权（{@code @PreAuthorize}）的验证。
 *
 * <p>验证三件事：</p>
 * <ol>
 *   <li>有对应权限码 → 放行</li>
 *   <li>无对应权限码 → 返回 403（<b>不是 500</b>，这是本步要修的重点）</li>
 *   <li>未登录 → 返回 401（由过滤器链处理，与 403 区分）</li>
 * </ol>
 *
 * <p>为了验证 403，需要创建一个<b>只有部分权限</b>的临时账号。
 * admin 拥有全部 20 个权限，测不出拒绝场景。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class MethodSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AuthService authService;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private SessionStore sessionStore;

    /** 临时账号的 userId，用于清理会话 */
    private Long limitedUserId;

    @AfterEach
    void cleanup() {
        if (limitedUserId != null) {
            sessionStore.delete(limitedUserId);
        }
    }

    /**
     * 创建一个只有 view 权限、没有 add 权限的临时账号。
     *
     * @return 该账号的 userId
     */
    private Long createLimitedUser() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String username = "limited-" + suffix;

        // 密码哈希复用种子 admin 的（同一个明文 Admin@123456），省去 BCrypt 计算
        String hash = jdbc.queryForObject(
                "SELECT password_hash FROM sys_user WHERE username = 'admin'", String.class);

        jdbc.update("""
                INSERT INTO sys_user (id, username, password_hash, nickname, status, deleted)
                VALUES (?, ?, ?, ?, 'ENABLED', 0)
                """, 900000000L + Math.abs(username.hashCode()), username, hash, "受限用户");

        Long userId = jdbc.queryForObject(
                "SELECT id FROM sys_user WHERE username = ?", Long.class, username);

        // 建一个只有 view 权限的角色
        Long roleId = 900000001L;
        jdbc.update("""
                INSERT IGNORE INTO sys_role (id, name, code, description, status, deleted)
                VALUES (?, '只读角色', ?, '仅用于测试 403', 'ENABLED', 0)
                """, roleId, "ROLE_TEST_VIEW_" + suffix);

        // 只授予 exam:project:view，不授予 add
        jdbc.update("""
                INSERT INTO sys_user_role (id, user_id, role_id) VALUES (?, ?, ?)
                """, 900000002L + Math.abs(username.hashCode()), userId, roleId);
        jdbc.update("""
                INSERT INTO sys_role_permission (id, role_id, permission_id)
                SELECT ?, ?, id FROM sys_permission WHERE code = 'exam:project:view'
                """, 900000003L + Math.abs(username.hashCode()), roleId);

        this.limitedUserId = userId;
        return userId;
    }

    /** 登录指定账号，返回 token */
    private String login(String username, String password) {
        LoginDTO dto = new LoginDTO();
        dto.setUsername(username);
        dto.setPassword(password);
        LoginVO vo = authService.login(dto);
        assertNotNull(vo.getToken());
        return vo.getToken();
    }

    @Test
    @DisplayName("admin 有 exam:project:add 权限，应放行")
    void 有权限应放行() throws Exception {
        String token = login("admin", "Admin@123456");

        ExamProjectSaveDTO dto = new ExamProjectSaveDTO();
        dto.setName("权限测试项目-" + UUID.randomUUID().toString().substring(0, 6));
        dto.setStatus("ENABLED");

        mockMvc.perform(post("/exam/projects")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }

    @Test
    @DisplayName("只有 view 权限的账号调新增接口，应返回 403 而不是 500")
    void 无权限应返回403() throws Exception {
        Long userId = createLimitedUser();
        String username = jdbc.queryForObject(
                "SELECT username FROM sys_user WHERE id = ?", String.class, userId);

        String token = login(username, "Admin@123456");

        ExamProjectSaveDTO dto = new ExamProjectSaveDTO();
        dto.setName("不该被创建-" + UUID.randomUUID().toString().substring(0, 6));
        dto.setStatus("ENABLED");

        mockMvc.perform(post("/exam/projects")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(dto)))
                .andExpect(status().isOk())
                // 关键断言：必须是 403，不能是 500
                .andExpect(jsonPath("$.code").value(ResultCode.FORBIDDEN.getCode()))
                .andExpect(jsonPath("$.message").value(ResultCode.FORBIDDEN.getMessage()));
    }

    @Test
    @DisplayName("只有 view 权限的账号调查询接口，应放行（证明权限是按接口细分的）")
    void 有view权限应能查询() throws Exception {
        Long userId = createLimitedUser();
        String username = jdbc.queryForObject(
                "SELECT username FROM sys_user WHERE id = ?", String.class, userId);

        String token = login(username, "Admin@123456");

        // 查询接口当前还没加 @PreAuthorize，但已通过认证，应能访问
        mockMvc.perform(get("/exam/projects")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }

    @Test
    @DisplayName("未登录调新增接口应返回 401，与 403 区分")
    void 未登录应返回401() throws Exception {
        ExamProjectSaveDTO dto = new ExamProjectSaveDTO();
        dto.setName("未登录-" + UUID.randomUUID().toString().substring(0, 6));
        dto.setStatus("ENABLED");

        mockMvc.perform(post("/exam/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(ResultCode.UNAUTHORIZED.getCode()));
    }
}
