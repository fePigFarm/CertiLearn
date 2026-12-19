package com.certilearn.system.controller;

import com.certilearn.common.result.ResultCode;
import com.certilearn.security.SessionStore;
import com.certilearn.system.dto.LoginDTO;
import com.certilearn.system.service.AuthService;
import com.certilearn.system.vo.LoginVO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * {@code POST /auth/logout} 的验证。
 *
 * <p>核心验证：登出后 Redis 会话被删除，同一 token 立即失效。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
class LogoutControllerTest {

    private static final String LOGOUT_URL = "/auth/logout";
    private static final String ME_URL = "/auth/me";
    private static final Long ADMIN_ID = 1L;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AuthService authService;

    @Autowired
    private SessionStore sessionStore;

    @AfterEach
    void cleanup() {
        sessionStore.delete(ADMIN_ID);
    }

    private String login() {
        LoginDTO dto = new LoginDTO();
        dto.setUsername("admin");
        dto.setPassword("Admin@123456");
        LoginVO vo = authService.login(dto);
        assertNotNull(vo.getToken());
        return vo.getToken();
    }

    @Test
    @DisplayName("登出应删除 Redis 会话")
    void 登出应删除会话() throws Exception {
        String token = login();

        // 登录后会话存在
        assertTrue(sessionStore.exists(ADMIN_ID), "登录后应有会话");

        mockMvc.perform(post(LOGOUT_URL).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        // 会话应被删除
        assertFalse(sessionStore.exists(ADMIN_ID), "登出后会话应被删除");
    }

    @Test
    @DisplayName("登出后同一 token 立即失效（核心安全保证）")
    void 登出后token应立即失效() throws Exception {
        String token = login();

        // 登出前能访问
        mockMvc.perform(get(ME_URL).header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.code").value(200));

        // 登出
        mockMvc.perform(post(LOGOUT_URL).header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.code").value(200));

        // 同一个 token 再访问 → 401
        // 注意：token 本身签名有效、未过期，失效是因为 Redis 会话没了
        mockMvc.perform(get(ME_URL).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(ResultCode.UNAUTHORIZED.getCode()));
    }

    @Test
    @DisplayName("未登录调登出应返回 401")
    void 未登录应返回401() throws Exception {
        mockMvc.perform(post(LOGOUT_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(ResultCode.UNAUTHORIZED.getCode()));
    }

    @Test
    @DisplayName("重复登出应幂等，不报错")
    void 重复登出应幂等() throws Exception {
        String token = login();

        // 第一次登出
        mockMvc.perform(post(LOGOUT_URL).header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.code").value(200));

        // 第二次登出：此时 token 已失效，会 401（因为需要认证）
        // 这是预期行为——已登出的用户本来就不该再调用任何需认证的接口
        mockMvc.perform(post(LOGOUT_URL).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(ResultCode.UNAUTHORIZED.getCode()));
    }

    @Test
    @DisplayName("登出不影响其他用户的会话")
    void 登出不影响其他用户() throws Exception {
        String adminToken = login();
        assertTrue(sessionStore.exists(ADMIN_ID));

        // 手动造一个「其他用户」的会话（userId=999999）
        Long otherUserId = 999999L;
        sessionStore.save(otherUserId, new com.certilearn.security.LoginSession(
                "other-jti", java.util.List.of("exam:project:view")));
        assertTrue(sessionStore.exists(otherUserId));

        // admin 登出
        mockMvc.perform(post(LOGOUT_URL).header("Authorization", "Bearer " + adminToken))
                .andExpect(jsonPath("$.code").value(200));

        // admin 的会话没了，其他用户的还在
        assertFalse(sessionStore.exists(ADMIN_ID), "admin 会话应被删除");
        assertTrue(sessionStore.exists(otherUserId), "其他用户的会话不应受影响");

        // 清理
        sessionStore.delete(otherUserId);
    }
}
