package com.certilearn.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 注册请求参数。
 *
 * <p>本期不含手机号和短信验证码，用图形验证码代替。</p>
 */
@Data
public class RegisterDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 登录账号。
     *
     * <p>限制为字母、数字、下划线，3-50 字符。原因：</p>
     * <ul>
     *   <li>不含空格和特殊符号，避免前端表单和日志里出现歧义</li>
     *   <li>长度下限 3 防止 {@code a}、{@code ab} 这类无意义账号</li>
     *   <li>与 {@code sys_user.username varchar(50)} 对齐</li>
     * </ul>
     */
    @NotBlank(message = "账号不能为空")
    @Size(min = 3, max = 50, message = "账号长度应为 3-50 个字符")
    @Pattern(regexp = "^[a-zA-Z0-9_]+$", message = "账号只能包含字母、数字和下划线")
    private String username;

    /**
     * 明文密码。
     *
     * <p>上限 72 是 BCrypt 的硬限制：超出部分会被静默忽略。
     * 下限 8 是最基本的要求——更短的密码在离线爆破面前几乎无抵抗力。</p>
     *
     * <p><b>注意</b>：这里只校验长度。是否要求含大小写/数字/符号，
     * 属于密码策略，应作为可配置项，不在 DTO 里硬编码。
     * 当前阶段用长度下限 + BCrypt 慢哈希，已能抵抗大部分离线攻击。</p>
     */
    @NotBlank(message = "密码不能为空")
    @Size(min = 8, max = 72, message = "密码长度应为 8-72 个字符")
    private String password;

    /** 昵称，用于界面展示。为空时前端可回退显示 username */
    @Size(max = 50, message = "昵称不能超过 50 个字符")
    private String nickname;

    /**
     * 验证码的 key。
     *
     * <p>由 {@code GET /auth/captcha} 返回，前端需原样回传。
     * 服务端据此从 Redis 取出答案比对。</p>
     */
    @NotBlank(message = "验证码标识不能为空")
    private String captchaKey;

    /** 用户输入的验证码字符 */
    @NotBlank(message = "验证码不能为空")
    @Size(max = 10, message = "验证码格式不正确")
    private String captchaCode;
}
