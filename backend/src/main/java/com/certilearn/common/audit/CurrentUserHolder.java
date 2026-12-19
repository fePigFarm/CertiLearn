package com.certilearn.common.audit;

import com.certilearn.security.JwtAuthentication;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * 当前登录用户的持有者。
 *
 * <h3>为什么需要这个类</h3>
 * <p>{@link AuditMetaObjectHandler} 和 {@link AuditParamInterceptor} 都运行在
 * MyBatis 的持久化层，那里没有 Controller 的 {@code Authentication} 参数可用。</p>
 *
 * <p>但它们和业务代码在<b>同一个请求线程</b>里执行，所以可以从
 * {@code SecurityContext} 取到当前用户。</p>
 *
 * <h3>为什么 {@code SecurityContext} 能取到</h3>
 * <p>{@code SecurityContextHolder} 底层是 {@code ThreadLocal}。
 * {@code JwtAuthenticationFilter} 在请求进入时把 {@link JwtAuthentication}
 * 放进当前线程，之后同一线程的任何代码都能读到。</p>
 *
 * <h3>什么时候取不到</h3>
 * <ul>
 *   <li><b>未登录的请求</b>：公开接口（登录、注册）没有认证信息</li>
 *   <li><b>定时任务</b>：没有 HTTP 请求，也就没有 {@code SecurityContext}</li>
 *   <li><b>单元测试</b>：除非显式设置上下文</li>
 *   <li><b>启动初始化</b>：应用启动时没有用户</li>
 * </ul>
 *
 * <p>这些情况返回 {@code null}，由调用方决定如何处理（跳过填充，而不是抛异常）。</p>
 */
public final class CurrentUserHolder {

    private CurrentUserHolder() {
        // 工具类不允许实例化
    }

    /**
     * 获取当前登录用户ID。
     *
     * @return 用户ID；未登录或非 JWT 认证时返回 {@code null}
     */
    public static Long getUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        // 只认自己的 JwtAuthentication。
        // 其他类型（如匿名用户 AnonymousAuthenticationToken）一律视为未登录
        if (authentication instanceof JwtAuthentication jwtAuth) {
            return jwtAuth.getUserId();
        }
        return null;
    }
}
