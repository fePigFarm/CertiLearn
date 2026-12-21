package com.certilearn.security;

import com.certilearn.common.logging.TraceIdFilter;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;

/**
 * JWT 认证过滤器。
 *
 * <p>职责：从请求头取出 token，验签，查 Redis 会话，把 {@link JwtAuthentication}
 * 放进 {@code SecurityContext}。</p>
 *
 * <p><b>只负责「尝试认证」，不负责「拒绝访问」。</b>没有 token 或 token 无效时
 * 不建立身份，直接放行到后续环节。是否允许访问由 {@code SecurityConfig} 里的
 * 授权规则判断。这样登录接口等公开路径不需要 token 也能访问，
 * 不必在这里再维护一份白名单。</p>
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);

    /** 请求头名称 */
    private static final String HEADER = "Authorization";

    /** token 前缀。注意 Bearer 后面有一个空格 */
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtUtil jwtUtil;
    private final SessionStore sessionStore;

    public JwtAuthenticationFilter(JwtUtil jwtUtil, SessionStore sessionStore) {
        this.jwtUtil = jwtUtil;
        this.sessionStore = sessionStore;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String token = extractToken(request);

        // 没有 token：不建立身份，直接放行。
        // 后续 AuthorizationFilter 会根据 SecurityConfig 判断该接口是否允许匿名访问
        if (token == null) {
            filterChain.doFilter(request, response);
            return;
        }

        try {
            // ① 验签 + 校验过期 + 校验 iss。任何一项不通过都抛 JwtException
            Claims claims = jwtUtil.parse(token);
            Long userId = jwtUtil.getUserId(claims);
            String jti = jwtUtil.getJti(claims);

            // ② 查 Redis 会话。这一步回答「这次登录还有效吗」
            Optional<LoginSession> session = sessionStore.find(userId);

            if (session.isPresent() && session.get().matchesJti(jti)) {
                // ③ 会话有效：建立身份对象。权限码来自 Redis，不是 token
                JwtAuthentication authentication = new JwtAuthentication(
                        userId, jti, session.get().permissions());
                SecurityContextHolder.getContext().setAuthentication(authentication);

                // ④ 把 userId 写进 MDC，让本次请求后续每一行日志都带上「谁触发的」。
                //    只能写在这里：TraceIdFilter 执行时还没验 token，不知道是谁。
                //    清理由 TraceIdFilter 的 finally 统一负责，这里只管写
                MDC.put(TraceIdFilter.USER_ID, String.valueOf(userId));
            } else {
                // 会话不存在（已登出/被禁用）或 jti 不匹配（被顶下线）
                log.debug("会话无效 userId={} 会话存在={}", userId, session.isPresent());
            }
        } catch (JwtException e) {
            // 签名错误、已过期、格式非法。不建立身份，由后续授权环节拒绝
            log.debug("token 校验失败：{}", e.getMessage());
        } catch (Exception e) {
            // Redis 异常等。fail-closed：不建立身份，请求会在授权环节被拒。
            // 若放行，等于 Redis 抖动期间全站无鉴权
            log.warn("认证过程异常，按未认证处理", e);
        }

        filterChain.doFilter(request, response);
    }

    /**
     * 从 {@code Authorization} 头提取 token。
     *
     * @return token 字符串；头缺失或格式不符时返回 null
     */
    private String extractToken(HttpServletRequest request) {
        String header = request.getHeader(HEADER);
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            return null;
        }
        String token = header.substring(BEARER_PREFIX.length()).trim();
        return token.isEmpty() ? null : token;
    }
}
