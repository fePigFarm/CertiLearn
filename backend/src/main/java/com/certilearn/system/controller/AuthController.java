package com.certilearn.system.controller;

import com.certilearn.common.result.Result;
import com.certilearn.security.JwtAuthentication;
import com.certilearn.system.dto.LoginDTO;
import com.certilearn.system.dto.RegisterDTO;
import com.certilearn.system.service.AuthService;
import com.certilearn.system.vo.LoginVO;
import com.certilearn.system.vo.MeVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 认证接口。
 *
 * <p>路径 {@code /auth}，叠加 {@code context-path: /api} 后实际为 {@code /api/auth}。</p>
 *
 * <p>放在 {@code controller} 包下而不是 {@code controller.admin}：
 * 登录接口同时服务于后台和将来可能的其他端，不属于某个具体的 API 面。</p>
 */
@Tag(name = "认证", description = "登录、登出")
@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /**
     * 账号密码登录。
     *
     * <p>成功后返回 JWT，前端后续请求放在请求头：
     * {@code Authorization: Bearer <token>}。</p>
     *
     * <p>失败时统一返回 401「账号或密码错误」，不区分"用户不存在"和"密码错误"，
     * 防止攻击者据此枚举有效账号。</p>
     *
     * @param dto 账号与明文密码
     * @return token、有效期、用户信息、权限码列表
     */
    @Operation(summary = "登录", description = "账号密码登录，成功返回 JWT")
    @PostMapping("/login")
    public Result<LoginVO> login(@RequestBody @Valid LoginDTO dto) {
        return Result.ok(authService.login(dto));
    }

    /**
     * 注册新账号。
     *
     * <p><b>为什么这个接口必须 permitAll</b>：新用户还没有账号，
     * 不可能持有 token。若要求认证，就形成「要注册才能拿 token，
     * 要 token 才能注册」的死循环。已在 {@code SecurityConfig} 中放行。</p>
     *
     * <p><b>为什么返回 {@code Result<Void>} 而不是用户信息</b>：
     * 注册只是建账号，前端拿到成功即可跳转登录页。
     * 返回用户信息会诱导前端「注册后直接当已登录」，跳过验证密码记没记住这一步。</p>
     *
     * @param dto 注册请求（含验证码）
     * @return 成功响应，无数据
     */
    @Operation(summary = "注册", description = "校验验证码后创建账号，不返回 token")
    @PostMapping("/register")
    public Result<Void> register(@RequestBody @Valid RegisterDTO dto) {
        authService.register(dto);
        return Result.ok();
    }

    /**
     * 获取当前登录者信息。
     *
     * <p><b>本接口不需要任何请求参数</b>——身份从 {@code SecurityContext} 取，
     * 那里已经由 {@code JwtAuthenticationFilter} 填好了。</p>
     *
     * <p><b>为什么用 {@code @AuthenticationPrincipal} 而不是手动取 SecurityContext</b>：
     * Spring Security 提供了参数解析器，直接把 {@code getPrincipal()} 的结果注入到方法参数。
     * 比 {@code SecurityContextHolder.getContext().getAuthentication()} 更简洁，
     * 且天然避免了「忘了判空」的 NPE。</p>
     *
     * <p>注意 {@code principal} 的类型是 {@code Long}（userId），
     * 因为 {@code JwtAuthentication.getPrincipal()} 返回的就是它。</p>
     *
     * <p><b>权限码从哪来</b>：{@code JwtAuthentication.getAuthorities()} 是
     * {@code GrantedAuthority} 集合，需要转回 {@code List<String>}。
     * 这里直接遍历转换，保持 Service 层不依赖 Spring Security 的类型。</p>
     *
     * @param authentication 当前认证对象，由 Spring 注入
     * @return 当前用户信息与权限码
     */
    @Operation(summary = "获取当前登录者信息", description = "前端刷新页面时用于验证 token 是否仍有效")
    @GetMapping("/me")
    public Result<MeVO> me(Authentication authentication) {
        JwtAuthentication jwtAuth = (JwtAuthentication) authentication;

        // GrantedAuthority 转回字符串列表。Service 层只关心权限码本身，
        // 不应该依赖 Spring Security 的类型
        List<String> permissions = jwtAuth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .toList();

        return Result.ok(authService.me(jwtAuth.getUserId(), permissions));
    }

    /**
     * 登出。
     *
     * <p><b>只做一件事：删除 Redis 中的会话。</b>JWT 本身不做处理——
     * 它是客户端持有的字符串，服务端无法收回。但会话删除后，
     * 过滤器查不到记录，下一个请求就会返回 401。</p>
     *
     * <p><b>前端仍需自己删掉 localStorage 里的 token</b>：服务端删的是「凭证的有效性」，
     * 前端删的是「本地副本」。两者都要做，缺一不可。</p>
     *
     * <p><b>为什么需要认证</b>：{@code userId} 从 {@code SecurityContext} 取。
     * 未登录的人调用会得到 401——登出本来就是「已登录用户的操作」。</p>
     *
     * @param authentication 当前认证对象，由 Spring 注入
     * @return 成功响应，无数据
     */
    @Operation(summary = "登出", description = "删除服务端会话，token 立即失效")
    @PostMapping("/logout")
    public Result<Void> logout(Authentication authentication) {
        JwtAuthentication jwtAuth = (JwtAuthentication) authentication;
        authService.logout(jwtAuth.getUserId());
        return Result.ok();
    }
}
