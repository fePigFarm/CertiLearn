package com.certilearn.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 用户新增 / 修改的请求参数。
 *
 * <h3>本 DTO 最特殊的地方：密码是可选的</h3>
 * <p>{@code password} 在<b>新增时必填，修改时可空</b>：</p>
 * <ul>
 *   <li>新增：必须提供，Service 会 {@code encode} 后入库</li>
 *   <li>修改：为空表示<b>不修改密码</b>，Service 保留原哈希</li>
 * </ul>
 *
 * <p>所以 DTO 上只校验长度，不用 {@code @NotBlank}——否则修改时不传密码会校验失败。
 * 「新增必填」的约束由 Service 层判断。</p>
 */
@Data
public class SysUserSaveDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键。新增时为 null */
    private Long id;

    /**
     * 登录账号，业务唯一。
     *
     * <p><b>修改时此字段被忽略</b>——账号创建后不可变。
     * 理由：账号会出现在日志、审计记录里，改动导致追溯困难；
     * 且用户已经用这个账号登录，改名会造成困惑。</p>
     */
    @NotBlank(message = "账号不能为空")
    @Size(min = 3, max = 50, message = "账号长度应为 3-50 个字符")
    @Pattern(regexp = "^[a-zA-Z0-9_]+$", message = "账号只能包含字母、数字和下划线")
    private String username;

    /**
     * 明文密码。
     *
     * <p>新增必填，修改可空（空 = 不改密码）。</p>
     *
     * <p>上限 72 是 BCrypt 的硬限制：超出部分会被静默忽略。
     * 下限 8 是最基本的要求——更短的密码在离线爆破面前几乎无抵抗力。</p>
     */
    @Size(min = 8, max = 72, message = "密码长度应为 8-72 个字符")
    private String password;

    /** 昵称，用于界面展示 */
    @Size(max = 50, message = "昵称不能超过 50 个字符")
    private String nickname;

    /** 手机号 */
    @Size(max = 20, message = "手机号不能超过 20 个字符")
    private String phone;

    /** 邮箱 */
    @Size(max = 100, message = "邮箱不能超过 100 个字符")
    private String email;

    /** 状态：ENABLED / DISABLED。改为 DISABLED 会立即踢下线 */
    @NotBlank(message = "状态不能为空")
    @Size(max = 20, message = "状态长度不能超过 20")
    private String status;

    /**
     * 角色ID列表。
     *
     * <p><b>覆盖式更新</b>：</p>
     * <ul>
     *   <li>{@code null} 表示「不修改角色」</li>
     *   <li>空数组表示「清空所有角色」</li>
     *   <li>非空数组表示「设置为这些角色」</li>
     * </ul>
     */
    private List<Long> roleIds;
}
