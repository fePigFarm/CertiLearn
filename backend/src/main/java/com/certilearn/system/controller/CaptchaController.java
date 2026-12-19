package com.certilearn.system.controller;

import com.certilearn.common.result.Result;
import com.certilearn.security.CaptchaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 图形验证码接口。
 *
 * <p>必须在 {@code SecurityConfig} 中放行：获取验证码是注册的前置步骤，
 * 此时用户还没登录，不能要求 token。</p>
 */
@Tag(name = "认证", description = "验证码、登录、注册")
@RestController
@RequestMapping("/auth")
public class CaptchaController {

    private final CaptchaService captchaService;

    public CaptchaController(CaptchaService captchaService) {
        this.captchaService = captchaService;
    }

    /**
     * 生成图形验证码。
     *
     * <p>返回 {@code captchaKey} 和图片 base64。前端展示图片，
     * 用户输入后把 {@code captchaKey + 输入的字符} 一并提交给注册接口。</p>
     *
     * @return 验证码 key 与图片 base64
     */
    @Operation(summary = "获取图形验证码", description = "返回 key 和图片 base64，有效期 2 分钟，一次性使用")
    @GetMapping("/captcha")
    public Result<CaptchaService.CaptchaResult> captcha() {
        return Result.ok(captchaService.generate());
    }
}
