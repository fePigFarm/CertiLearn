package com.certilearn.system.controller;

import com.certilearn.common.result.Result;
import com.certilearn.system.dto.LoginDTO;
import com.certilearn.system.service.AuthService;
import com.certilearn.system.vo.LoginVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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
}
