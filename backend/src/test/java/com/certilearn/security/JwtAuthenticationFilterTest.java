package com.certilearn.security;

import com.certilearn.system.dto.LoginDTO;
import com.certilearn.system.service.AuthService;
import com.certilearn.system.vo.LoginVO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * JWT 过滤器接入后的端到端验证。
 *
 * <p>验证三件事：带合法 token 能访问受保护接口、不带/伪造 token 被 401 拦截、
 * 登录接口本身不需要 token。</p>
 *
 * <p>依赖种子数据：admin / Admin@123456。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
class JwtAuthenticationFilterTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AuthService authService;

    @Autowired
    private SessionStore sessionStore;

    private static final Long ADMIN_ID = 1L;

    @AfterEach
    void cleanup() {
        sessionStore.delete(ADMIN_ID);
    }

    /** 登录拿一个真实 token */
    private String login() {
        LoginDTO dto = new LoginDTO();
        dto.setUsername("admin");
        dto.setPassword("Admin@123456");
        LoginVO vo = authService.login(dto);
        assertNotNull(vo.getToken());
        return vo.getToken();
    }

    @Test
    @DisplayName("带合法 token 应能访问受保护接口")
    void 带合法token应放行() throws Exception {
        String token = login();

        mockMvc.perform(get("/exam/projects")
                        .param("pageNum", "1")
                        .param("pageSize", "1")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }

    @Test
    @DisplayName("不带 token 应返回 401")
    void 不带token应返回401() throws Exception {
        mockMvc.perform(get("/exam/projects"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(401));
    }

    @Test
    @DisplayName("伪造签名的 token 应返回 401")
    void 伪造token应返回401() throws Exception {
        String token = login();
        String[] parts = token.split("\\.");

        String forgedPayload = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(
                "{\"sub\":\"999\",\"uid\":999,\"jti\":\"fake\",\"iss\":\"certilearn\"}".getBytes());
        String forged = parts[0] + "." + forgedPayload + "." + parts[2];

        mockMvc.perform(get("/exam/projects")
                        .header("Authorization", "Bearer " + forged))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(401));
    }

    @Test
    @DisplayName("格式非法的 token 应返回 401")
    void 格式非法应返回401() throws Exception {
        mockMvc.perform(get("/exam/projects")
                        .header("Authorization", "Bearer not-a-jwt"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(401));
    }

    @Test
    @DisplayName("登录接口不需要 token 即可访问")
    void 登录接口应放行() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"admin","password":"Admin@123456"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }

    @Test
    @DisplayName("会话被删除后 token 立即失效（禁用账号/登出的效果）")
    void 会话删除后token应失效() throws Exception {
        String token = login();

        mockMvc.perform(get("/exam/projects")
                        .header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.code").value(200));

        // 模拟禁用账号：删除 Redis 会话
        sessionStore.delete(ADMIN_ID);

        // token 签名有效、没过期，但没有会话 → 401
        mockMvc.perform(get("/exam/projects")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(401));
    }

    @Test
    @DisplayName("被新登录顶替后旧 token 立即失效")
    void 被顶替后旧token应失效() throws Exception {
        String oldToken = login();
        String newToken = login();

        mockMvc.perform(get("/exam/projects")
                        .header("Authorization", "Bearer " + newToken))
                .andExpect(jsonPath("$.code").value(200));

        // 旧 token 签名有效，但 jti 不匹配 → 401
        mockMvc.perform(get("/exam/projects")
                        .header("Authorization", "Bearer " + oldToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(401));
    }
}
