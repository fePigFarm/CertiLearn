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

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * {@code GET /auth/me} 的验证。
 *
 * <p>验证：带有效 token 返回用户信息、不带 token 返回 401、
 * 会话删除后返回 401、返回的字段符合契约。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
class MeControllerTest {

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
    @DisplayName("带有效 token 应返回用户信息与权限码")
    void 带token应返回用户信息() throws Exception {
        String token = login();

        mockMvc.perform(get(ME_URL).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                // userId 应为字符串（雪花ID防精度丢失）
                .andExpect(jsonPath("$.data.userId").value("1"))
                .andExpect(jsonPath("$.data.username").value("admin"))
                .andExpect(jsonPath("$.data.nickname").value("超级管理员"))
                .andExpect(jsonPath("$.data.permissions").isArray())
                .andExpect(jsonPath("$.data.permissions.length()").value(20));
    }

    @Test
    @DisplayName("不应返回 token 和 expiresIn（契约与 LoginVO 不同）")
    void 不应返回token字段() throws Exception {
        String token = login();

        String response = mockMvc.perform(get(ME_URL).header("Authorization", "Bearer " + token))
                .andReturn().getResponse().getContentAsString();

        // 本接口的输入就是 token，没必要再返回一遍
        org.junit.jupiter.api.Assertions.assertFalse(response.contains("\"token\""),
                "不应返回 token 字段，实际：" + response);
        org.junit.jupiter.api.Assertions.assertFalse(response.contains("expiresIn"),
                "不应返回 expiresIn 字段");
        // 也不应泄露密码哈希
        org.junit.jupiter.api.Assertions.assertFalse(response.contains("passwordHash"));
    }

    @Test
    @DisplayName("不带 token 应返回 401")
    void 不带token应返回401() throws Exception {
        mockMvc.perform(get(ME_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(ResultCode.UNAUTHORIZED.getCode()));
    }

    @Test
    @DisplayName("会话被删除后 token 立即失效")
    void 会话删除后应返回401() throws Exception {
        String token = login();

        // 确认有效
        mockMvc.perform(get(ME_URL).header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.code").value(200));

        // 删除会话（模拟禁用账号 / 登出）
        sessionStore.delete(ADMIN_ID);

        // token 签名有效、未过期，但会话没了
        mockMvc.perform(get(ME_URL).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(ResultCode.UNAUTHORIZED.getCode()));
    }

    @Test
    @DisplayName("被新登录顶替后，旧 token 调 /me 应 401")
    void 被顶替后旧token应401() throws Exception {
        String oldToken = login();
        String newToken = login();

        // 新 token 可用
        mockMvc.perform(get(ME_URL).header("Authorization", "Bearer " + newToken))
                .andExpect(jsonPath("$.code").value(200));

        // 旧 token 的 jti 已不匹配
        mockMvc.perform(get(ME_URL).header("Authorization", "Bearer " + oldToken))
                .andExpect(jsonPath("$.code").value(ResultCode.UNAUTHORIZED.getCode()));
    }

    @Test
    @DisplayName("权限码来自 Redis 而非 token，改权限后刷新即可生效")
    void 权限码应来自Redis() throws Exception {
        String token = login();

        // 登录时有 20 个权限
        mockMvc.perform(get(ME_URL).header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.data.permissions.length()").value(20));

        // 直接改 Redis 会话，只留 1 个权限
        sessionStore.save(ADMIN_ID, new com.certilearn.security.LoginSession(
                sessionStore.find(ADMIN_ID).orElseThrow().jti(),
                java.util.List.of("exam:project:view")));

        // 同一个 token，权限立刻变成 1 个
        mockMvc.perform(get(ME_URL).header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.data.permissions.length()").value(1))
                .andExpect(jsonPath("$.data.permissions[0]").value("exam:project:view"));
    }
}
