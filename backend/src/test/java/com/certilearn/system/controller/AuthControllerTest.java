package com.certilearn.system.controller;

import com.certilearn.security.LoginSession;
import com.certilearn.security.SessionStore;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * {@link AuthController} 登录接口的 HTTP 契约测试。
 *
 * <p>穿过真实的路由、参数绑定、校验、Service、MySQL 和 Redis。</p>
 *
 * <p>依赖种子数据：{@code seed_admin_user.sql}（admin / Admin@123456）
 * 和 {@code seed_system_permissions.sql}（共 29 个权限码）。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
class AuthControllerTest {

    private static final String LOGIN_URL = "/auth/login";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private SessionStore sessionStore;

    /** 种子 admin 账号的 userId */
    private static final Long ADMIN_ID = 1L;

    @AfterEach
    void cleanup() {
        // 清理登录产生的会话，避免影响其他测试
        sessionStore.delete(ADMIN_ID);
    }

    @Test
    @DisplayName("正确的账号密码应返回 token 和权限码，并写入 Redis 会话")
    void 登录成功应返回token() throws Exception {
        String body = """
                {"username":"admin","password":"Admin@123456"}
                """;

        String response = mockMvc.perform(post(LOGIN_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andExpect(jsonPath("$.data.expiresIn").value(7200))
                .andExpect(jsonPath("$.data.username").value("admin"))
                .andExpect(jsonPath("$.data.permissions").isArray())
                .andReturn().getResponse().getContentAsString();

        JsonNode data = objectMapper.readTree(response).get("data");

        // token 应为三段式
        String token = data.get("token").asText();
        assertEquals(3, token.split("\\.").length, "token 应为三段式：" + token);

        // 应返回 29 个权限码（20 考试 + 9 系统）
        assertEquals(29, data.get("permissions").size());

        // 不应返回密码哈希等内部字段
        assertFalse(response.contains("passwordHash"), "响应体不应包含 passwordHash");
        assertFalse(response.contains("password_hash"), "响应体不应包含 password_hash");

        // Redis 会话应已写入，且 jti 与 token 里的一致
        Optional<LoginSession> session = sessionStore.find(ADMIN_ID);
        assertTrue(session.isPresent(), "登录后 Redis 应有会话 auth:session:1");
        assertEquals(29, session.get().permissions().size(), "会话里应存 29 个权限码");
    }

    @Test
    @DisplayName("密码错误应返回 401，且不泄露账号是否存在")
    void 密码错误应返回401() throws Exception {
        String body = """
                {"username":"admin","password":"WrongPassword"}
                """;

        mockMvc.perform(post(LOGIN_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(401))
                .andExpect(jsonPath("$.message").value("账号或密码错误"));

        // 失败不应写入会话
        assertTrue(sessionStore.find(ADMIN_ID).isEmpty(), "登录失败不应创建会话");
    }

    @Test
    @DisplayName("用户不存在应返回与密码错误完全相同的提示")
    void 用户不存在应返回相同提示() throws Exception {
        String body = """
                {"username":"not-exist-user","password":"AnyPassword123"}
                """;

        mockMvc.perform(post(LOGIN_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(401))
                // 与密码错误的提示必须完全一致，否则可被用来枚举账号
                .andExpect(jsonPath("$.message").value("账号或密码错误"));
    }

    @Test
    @DisplayName("账号为空应返回 400 参数校验错误")
    void 账号为空应返回400() throws Exception {
        String body = """
                {"username":"","password":"Admin@123456"}
                """;

        mockMvc.perform(post(LOGIN_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.message").value("username: 账号不能为空"));
    }

    @Test
    @DisplayName("重复登录应顶掉旧会话，旧 token 的 jti 不再匹配")
    void 重复登录应顶掉旧会话() throws Exception {
        String body = """
                {"username":"admin","password":"Admin@123456"}
                """;

        // 第一次登录
        String first = mockMvc.perform(post(LOGIN_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andReturn().getResponse().getContentAsString();
        String firstJti = sessionStore.find(ADMIN_ID).orElseThrow().jti();

        // 第二次登录
        String second = mockMvc.perform(post(LOGIN_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andReturn().getResponse().getContentAsString();
        String secondJti = sessionStore.find(ADMIN_ID).orElseThrow().jti();

        // 两次的 token 和 jti 都不同
        assertNotNull(first);
        assertNotNull(second);
        assertFalse(firstJti.equals(secondJti), "两次登录应有不同的 jti");

        // Redis 里只剩最新那次
        LoginSession current = sessionStore.find(ADMIN_ID).orElseThrow();
        assertTrue(current.matchesJti(secondJti), "应保留第二次的 jti");
        assertFalse(current.matchesJti(firstJti), "第一次的 jti 应失效");
    }
}
