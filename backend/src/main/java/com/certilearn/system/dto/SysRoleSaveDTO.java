package com.certilearn.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 角色新增 / 修改的请求参数。
 *
 * <h3>为什么新增和修改共用一个 DTO</h3>
 * <p>两者字段完全一致，靠 {@code id} 是否为 null 区分。</p>
 *
 * <p>唯一的行为差异是 <b>{@code code} 在修改时不允许变更</b>——
 * 这个约束由 Service 层保证（忽略传入的 code，保留原值），
 * 不在 DTO 上表达，因为 DTO 不知道自己处于哪种模式。</p>
 *
 * <h3>为什么权限列表放在保存 DTO 里</h3>
 * <p>新建角色时通常要同时勾选权限。分两步（先建角色，再分配权限）会出现
 * 「角色建好了但还没有任何权限」的中间状态，此时如果新建失败，
 * 会留下一个空角色。</p>
 *
 * <p>放在一起可以让 Service 在一个事务里完成两件事。</p>
 */
@Data
public class SysRoleSaveDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键。新增时为 null */
    private Long id;

    /** 角色名称，如「平台管理员」 */
    @NotBlank(message = "角色名称不能为空")
    @Size(max = 50, message = "角色名称不能超过 50 个字符")
    private String name;

    /**
     * 角色编码，业务唯一。
     *
     * <p>限制为大写字母、数字、下划线。理由：</p>
     * <ul>
     *   <li>编码会出现在日志和审计记录里，大写更醒目</li>
     *   <li>不含小写和特殊符号，避免「ROLE_admin」和「ROLE_ADMIN」被当成两个</li>
     *   <li>建议以 {@code ROLE_} 开头，符合 Spring Security 惯例</li>
     * </ul>
     *
     * <p><b>修改时此字段被忽略</b>——编码创建后不可变。</p>
     */
    @NotBlank(message = "角色编码不能为空")
    @Size(max = 50, message = "角色编码不能超过 50 个字符")
    @Pattern(regexp = "^[A-Z0-9_]+$", message = "角色编码只能包含大写字母、数字和下划线")
    private String code;

    /** 角色说明 */
    @Size(max = 500, message = "角色说明不能超过 500 个字符")
    private String description;

    /** 状态：ENABLED / DISABLED */
    @NotBlank(message = "状态不能为空")
    @Size(max = 20, message = "状态长度不能超过 20")
    private String status;

    /**
     * 权限ID列表。
     *
     * <p><b>覆盖式更新</b>：传什么就是什么。</p>
     * <ul>
     *   <li>{@code null} 表示「不修改权限」（修改角色时只改名称，不动权限）</li>
     *   <li>空数组表示「清空所有权限」</li>
     *   <li>非空数组表示「设置为这些权限」</li>
     * </ul>
     *
     * <p><b>区分 null 和空数组很重要</b>：如果都用空数组表示「不改」，
     * 就无法表达「清空权限」这个操作。</p>
     */
    private List<Long> permissionIds;
}
