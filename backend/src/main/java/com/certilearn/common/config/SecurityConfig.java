package com.certilearn.common.config;

import com.certilearn.common.result.Result;
import com.certilearn.common.result.ResultCode;
import com.certilearn.security.JwtAuthenticationFilter;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Spring Security 配置。
 *
 * <p>本类的作用是<b>接管 Spring Boot 的默认安全行为</b>，而不是新增功能。
 * Boot 的自动配置规则是「容器里没有该类型的 Bean 时才创建默认的」，
 * 因此只要这里声明了 {@link SecurityFilterChain}，Boot 就不再创建默认链。</p>
 *
 * <p><b>{@code @EnableMethodSecurity}</b> 开启方法级鉴权，让
 * {@code @PreAuthorize} 生效。Boot 3 默认不开启——不开启时注解<b>完全不生效
 * 也不报错</b>，是最难发现的一类配置失误。</p>
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    /**
     * 密码编码器，使用 BCrypt 算法。
     *
     * <p>数据库中 {@code sys_user.password_hash} 存的必须是 BCrypt 哈希，不能是明文。
     * BCrypt 自带随机盐（编码在哈希串内）且故意慢，用于抵抗离线爆破。</p>
     *
     * <p><b>校验密码必须用 {@link PasswordEncoder#matches}</b>，
     * 不能用 encode 后再 equals 比较——每次盐不同，结果永远不相等。</p>
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * 主过滤器链。请求先经过它，才到 {@code DispatcherServlet} 和 Controller。
     *
     * @param http        链构建器
     * @param jwtFilter   JWT 认证过滤器
     * @param objectMapper 用于把 401 响应体写成 JSON
     * @return 过滤器链
     * @throws Exception 配置错误时启动即失败
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   JwtAuthenticationFilter jwtFilter,
                                                   ObjectMapper objectMapper) throws Exception {
        http
                // CSRF 攻击依赖浏览器自动携带 Cookie；本项目令牌在 Authorization 头，
                // 浏览器不会自动携带，天然免疫。开着会导致所有写操作被 403 拦截
                .csrf(AbstractHttpConfigurer::disable)

                // 不创建也不读取 HttpSession。登录态存在 Redis，与此设置无关
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))

                // 关闭表单登录和 HTTP Basic：它们会返回 HTML 登录页或触发浏览器弹窗，
                // 与统一 JSON 响应体冲突
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)

                // 静态资源（上传的文件）不加安全相关的响应头。
                // Security 默认给所有响应加 Cache-Control: no-cache，这对静态资源是灾难：
                // 图片每次都要重新下载。文件名是 UUID，内容变了名字就变，
                // 可以放心让浏览器长期缓存
                .headers(headers -> headers
                        .cacheControl(cache -> cache.disable()))

                // 认证失败时的响应。
                // 必须自定义：@RestControllerAdvice 挂在 DispatcherServlet 之后，
                // 拿不到过滤器链里抛出的异常，默认会返回空 body 的 401，
                // 前端判断不到 code 字段
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, authException) ->
                                writeJson(response, objectMapper, ResultCode.UNAUTHORIZED)))

                // 请求授权规则
                .authorizeHttpRequests(auth -> auth
                        // 登录接口必须放行，否则没 token 的人永远登录不了
                        .requestMatchers("/auth/login").permitAll()
                        // 验证码是注册/登录的前置步骤，此时用户必然没有 token
                        .requestMatchers("/auth/captcha").permitAll()
                        // 注册接口：新用户没有账号，不可能带 token
                        .requestMatchers("/auth/register").permitAll()
                        // 接口文档放行，方便开发期调试
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        // 上传文件的访问路径。
                        // 必须放行：<img src="/api/files/..."> 是浏览器直接发起的请求，
                        // 不会带 Authorization 头（浏览器不会给 img 标签加自定义头），
                        // 不放行的话图片全部返回 401
                        .requestMatchers("/files/**").permitAll()
                        // 其余全部要求已认证
                        .anyRequest().authenticated())

                // 把 JWT 过滤器插到用户名密码过滤器之前。
                // 必须早于 AuthorizationFilter，否则判权限时 SecurityContext 还是空的
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    /**
     * 把统一响应体写入 response。
     *
     * <p>过滤器链里的异常无法被 {@code @RestControllerAdvice} 捕获，必须手动序列化。
     * HTTP 状态码保持 200，业务结果由 body 里的 {@code code} 表达，
     * 与项目其他接口一致——前端 axios 遇到非 2xx 会走 onRejected，
     * 拿不到后端给的 message。</p>
     */
    private static void writeJson(HttpServletResponse response,
                                  ObjectMapper objectMapper,
                                  ResultCode resultCode) throws java.io.IOException {
        response.setStatus(HttpServletResponse.SC_OK);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(
                objectMapper.writeValueAsString(Result.fail(resultCode)));
    }
}
