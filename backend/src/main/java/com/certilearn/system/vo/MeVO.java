package com.certilearn.system.vo;

import com.certilearn.common.jackson.JsonLongToString;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 当前登录者的信息，用于 {@code GET /auth/me}。
 *
 * <p><b>与 {@link LoginVO} 的区别</b>：本类不返回 {@code token} 和 {@code expiresIn}——
 * 调用这个接口时 token 已经在客户端手里了。复用 {@code LoginVO} 会让那两个字段
 * 永远是 null，契约变得模糊。</p>
 *
 * <p><b>这个接口的用途</b>：前端刷新页面后，用本地存的 token 调一次，
 * 判断「还能不能继续用」：</p>
 * <pre>
 * 200 → token 有效，拿到用户信息和权限，进首页
 * 401 → token 失效，清掉本地 token，跳登录页
 * </pre>
 *
 * <p>顺带返回最新的 {@code permissions}：管理员改了权限后，用户刷新页面
 * 就能拿到新的权限码，不需要重新登录。</p>
 */
@Data
public class MeVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 用户ID。
     *
     * <p>标 {@link JsonLongToString}：雪花ID 是 19 位 Long，超出 JavaScript
     * 安全整数范围（2^53），前端直接解析会精度丢失（末几位变 0）。</p>
     */
    @JsonLongToString
    private Long userId;

    /** 登录账号 */
    private String username;

    /** 昵称，用于界面展示 */
    private String nickname;

    /**
     * 头像相对路径，如 {@code avatar/2026/12/xxx.png}。
     *
     * <p><b>返回相对路径而不是完整 URL</b>：与数据库存储保持一致。
     * 前端拼接 {@code /api/files/} 前缀即可访问，换域名时前端配置改一处。</p>
     *
     * <p>为 {@code null} 表示未设置头像，前端显示默认头像。</p>
     */
    private String avatar;

    /**
     * 权限码列表。
     *
     * <p>来自 Redis 会话，是<b>当前时刻</b>的权限，不是登录时快照。
     * 管理员改权限后，用户刷新页面即可看到变化。</p>
     */
    private List<String> permissions;
}
