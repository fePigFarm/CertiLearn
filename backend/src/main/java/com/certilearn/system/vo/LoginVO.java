package com.certilearn.system.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 登录成功的响应数据。
 *
 * <p><b>返回哪些字段、不返回哪些字段</b>：</p>
 * <ul>
 *   <li>{@code token} —— 必需，前端存起来，后续请求放在 {@code Authorization} 头</li>
 *   <li>{@code expiresIn} —— 前端可用来做"即将过期"提示，或提前刷新</li>
 *   <li>{@code username / nickname} —— 界面右上角显示"你好，XXX"</li>
 *   <li>{@code permissions} —— 前端控制按钮和菜单显隐。<b>仅为体验优化，不是安全边界</b></li>
 * </ul>
 *
 * <p><b>为什么不返回 passwordHash / status / 创建时间等字段</b>：
 * 响应体的每个字段都是对外承诺。返回了密码哈希，等于把离线爆破的原料交给攻击者；
 * 返回了 status，前端可能自己实现"禁用判断"，绕过服务端校验。</p>
 *
 * <p><b>为什么返回 permissions 而不是 roles</b>：
 * 前端的判断依据应该是"能不能做这个操作"，不是"我是什么角色"。
 * 按角色判断会让前端代码与角色划分耦合，将来调整角色结构就要改前端。
 * 后端鉴权同样只认权限码，两边逻辑一致。</p>
 */
@Data
public class LoginVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * JWT 字符串，三段式。
     *
     * <p>前端后续请求放在请求头：{@code Authorization: Bearer <token>}。
     * 放请求头而不是 Cookie，是为了避免 CSRF——浏览器不会自动携带自定义请求头。</p>
     */
    private String token;

    /**
     * token 有效期（秒）。
     *
     * <p>与 JWT 的 {@code exp} 和 Redis 的 TTL 保持一致，三处同源，
     * 都来自 {@code certilearn.security.jwt.expire-seconds}。</p>
     */
    private Long expiresIn;

    /** 登录账号 */
    private String username;

    /** 昵称，用于界面展示 */
    private String nickname;

    /**
     * 权限码列表，如 {@code ["exam:project:add", ...]}。
     *
     * <p>前端用它控制按钮显隐。但用户完全可以直接调接口绕过前端，
     * 因此<b>后端每个接口仍必须用 {@code @PreAuthorize} 独立校验</b>。</p>
     */
    private List<String> permissions;
}
