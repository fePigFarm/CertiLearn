package com.certilearn.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 登录请求参数。
 *
 * <p><b>为什么只校验"非空"和"长度"，不校验密码复杂度</b>：
 * 复杂度规则只在<b>注册 / 改密码</b>时才有意义。
 * 登录时若要求"密码必须含大写字母"，老用户如果密码不满足，
 * 会得到"密码格式不对"这种误导性提示，实际是密码错误。
 * 登录阶段只做长度上限，防止超长输入打满内存。</p>
 *
 * <p><b>为什么字段名是 password 而不是 passwordHash</b>：
 * 这里接收的是用户输入的明文，Service 内部才用 BCrypt 与库中哈希比对。
 * 明文只在这一次请求的内存中存在，不会落库、不会进日志。</p>
 */
@Data
public class LoginDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 登录账号。与 sys_user.username 对应 */
    @NotBlank(message = "账号不能为空")
    @Size(max = 50, message = "账号长度不能超过 50")
    private String username;

    /**
     * 明文密码。
     *
     * <p>上限 72 是 BCrypt 的硬限制：BCrypt 只取前 72 字节参与计算，
     * 超出部分会被静默忽略。若允许更长的输入，用户可能以为后面的字符生效了，
     * 实际没有——这是难以察觉的坑。这里提前拒绝，让问题显性化。</p>
     */
    @NotBlank(message = "密码不能为空")
    @Size(max = 72, message = "密码长度不能超过 72")
    private String password;
}
