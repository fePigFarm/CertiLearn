package com.certilearn.support;

import com.certilearn.system.dto.LoginDTO;
import com.certilearn.system.service.AuthService;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * 自动携带 JWT 的 MockMvc 包装。
 *
 * <p>接入 JWT 过滤器后，所有受保护接口都要求 {@code Authorization} 头。
 * 业务接口测试的关注点是「请求/响应契约」，不该在每个 {@code perform} 里
 * 重复写登录和请求头。</p>
 *
 * <p>本类在每次 {@code perform} 前确保有一个有效 token，并自动加到请求头。
 * 测试类只需把字段类型从 {@link MockMvc} 改为本类，方法调用完全不变。</p>
 *
 * <p><b>注意</b>：本类走的是真实链路——真实登录、真实签 token、真实写 Redis，
 * 过滤器会被完整执行。不使用 {@code @WithMockUser} 之类的绕过手段。</p>
 */
public class AuthMockMvc {

    /** 种子管理员账号，由 seed_admin_user.sql 创建 */
    private static final String SEED_USERNAME = "admin";
    private static final String SEED_PASSWORD = "Admin@123456";

    private final MockMvc delegate;
    private final AuthService authService;

    /** 当前 token。懒加载：第一次 perform 时登录获取 */
    private String token;

    public AuthMockMvc(MockMvc delegate, AuthService authService) {
        this.delegate = delegate;
        this.authService = authService;
    }

    /**
     * 执行请求，自动带上 {@code Authorization: Bearer <token>}。
     *
     * @param requestBuilder 请求构建器
     * @return 执行结果
     * @throws Exception 请求执行失败
     */
    public ResultActions perform(RequestBuilder requestBuilder) throws Exception {
        if (requestBuilder instanceof MockHttpServletRequestBuilder builder) {
            // 已显式指定 Authorization 时尊重调用方，不覆盖
            if (builder.buildRequest(null).getHeader("Authorization") == null) {
                builder.header("Authorization", "Bearer " + currentToken());
            }
        }
        return delegate.perform(requestBuilder);
    }

    /**
     * 重新登录，换一个新 token。
     *
     * <p>用于需要验证「顶替下线」的测试：先调此方法拿到旧 token，
     * 再重新登录让旧 token 失效。</p>
     *
     * @return 登录得到的 token
     */
    public String login() {
        LoginDTO dto = new LoginDTO();
        dto.setUsername(SEED_USERNAME);
        dto.setPassword(SEED_PASSWORD);
        this.token = authService.login(dto).getToken();
        return this.token;
    }

    /** 取当前 token，未登录时先登录 */
    public String currentToken() {
        if (token == null) {
            login();
        }
        return token;
    }

    /** 直接暴露底层 MockMvc，供少数需要完全控制的场景使用 */
    public MockMvc raw() {
        return delegate;
    }
}
