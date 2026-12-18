package com.certilearn.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.Collection;
import java.util.List;

/**
 * 当前请求的身份对象。
 *
 * <p>Spring Security 规定 {@code SecurityContext} 里只能放 {@link Authentication} 类型的对象。
 * 本类实现该接口，承载「用户ID + 权限码」。</p>
 *
 * <p>本类只是<b>数据的容器</b>，不负责读取 token、不负责查 Redis。
 * 创建它的是 {@code JwtAuthenticationFilter}。</p>
 */
public class JwtAuthentication implements Authentication {

    private static final long serialVersionUID = 1L;

    /** 用户ID */
    private final Long userId;

    /** 本次登录的唯一标识 */
    private final String jti;

    /** 权限码包装后的集合，供 hasAuthority 比对 */
    private final List<GrantedAuthority> authorities;

    /**
     * 构造身份对象。
     *
     * @param userId      用户ID
     * @param jti         本次登录的唯一标识
     * @param permissions 权限码列表，如 {@code ["exam:project:add", ...]}
     */
    public JwtAuthentication(Long userId, String jti, List<String> permissions) {
        this.userId = userId;
        this.jti = jti;
        this.authorities = permissions.stream()
                .map(SimpleGrantedAuthority::new)
                .map(GrantedAuthority.class::cast)
                .toList();
    }

    public Long getUserId() {
        return userId;
    }

    public String getJti() {
        return jti;
    }

    /** 能干什么。返回权限码包装后的集合 */
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    /** 是谁。返回 userId */
    @Override
    public Object getPrincipal() {
        return userId;
    }

    /**
     * 凭证。token 认证不需要密码，返回 null。
     *
     * <p>认证已完成，后续不再需要原始 token；留在上下文里只会增加泄露风险。</p>
     */
    @Override
    public Object getCredentials() {
        return null;
    }

    /** 附加细节（IP、证书等）。本项目不需要，返回 null */
    @Override
    public Object getDetails() {
        return null;
    }

    /** 认证过了吗。本对象只在验签 + 查会话都通过后创建，所以恒为 true */
    @Override
    public boolean isAuthenticated() {
        return true;
    }

    /** 名称，用于日志和调试 */
    @Override
    public String getName() {
        return String.valueOf(userId);
    }

    /**
     * 设置认证状态。
     *
     * <p>接口要求实现，但本项目不存在「先创建后认证」的流程，
     * 因此只接受 true，传 false 直接抛异常，避免被误用。</p>
     */
    @Override
    public void setAuthenticated(boolean isAuthenticated) {
        if (!isAuthenticated) {
            throw new IllegalArgumentException("JwtAuthentication 创建即已认证，不支持设为未认证");
        }
    }
}
