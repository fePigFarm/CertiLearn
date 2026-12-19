package com.certilearn.system.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 角色，对应表 {@code sys_role}。
 *
 * <h3>角色是「权限的打包箱」</h3>
 * <p>角色本身不参与鉴权。{@code @PreAuthorize} 检查的永远是权限码，不是角色码。</p>
 *
 * <p>角色的价值在于<b>批量授权</b>：</p>
 * <pre>
 * 不用角色：给 50 个运营逐个授 20 个权限 → 1000 条关联记录
 * 用角色：  建一个「运营」角色授 20 个权限 → 50 条用户-角色关联 + 20 条角色-权限关联
 * </pre>
 *
 * <p>改权限时只需改角色那 20 条，50 个用户自动生效。</p>
 *
 * <h3>{@code code} 的 {@code ROLE_} 前缀</h3>
 * <p>这是 Spring Security 的历史惯例，用于 {@code hasRole("ADMIN")} 自动匹配
 * {@code ROLE_ADMIN}。本项目只用 {@code hasAuthority} 精确匹配权限码，
 * 所以前缀没有实际作用，保留是为了符合惯例。</p>
 */
@Data
@TableName("sys_role")
public class SysRole implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 角色ID */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 角色名称，如「平台管理员」 */
    private String name;

    /**
     * 角色编码，业务唯一，如 {@code ROLE_ADMIN}。
     *
     * <p>数据库有 {@code uk_code} 唯一索引。编码重复时抛 {@code DuplicateKeyException}，
     * 被全局异常处理器转成 409。</p>
     *
     * <p><b>修改角色时不允许改编码</b>：编码可能被日志、审计记录引用，
     * 改动会导致历史记录无法追溯。这个约束由 Service 层保证。</p>
     */
    private String code;

    /** 角色说明 */
    private String description;

    /**
     * 状态：ENABLED-启用，DISABLED-停用。
     *
     * <p>停用的角色，其权限<b>不参与鉴权</b>。五表联查的 SQL 里有
     * {@code AND r.status = 'ENABLED'} 这个条件。</p>
     *
     * <p>这与 {@code deleted} 的区别：{@code deleted} 是「记录作废」，
     * {@code status} 是「暂时不用但保留」。停用可随时恢复，删除不能。</p>
     */
    private String status;

    /** 创建人，指向 sys_user.id */
    @TableField(fill = FieldFill.INSERT)
    private Long createdBy;

    /** 更新人，指向 sys_user.id */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updatedBy;

    /** 创建时间，由数据库默认值填充 */
    private LocalDateTime createdAt;

    /** 更新时间，由数据库 ON UPDATE 维护 */
    private LocalDateTime updatedAt;

    /**
     * 逻辑删除：0-未删除，1-已删除。
     *
     * <p>删除角色前必须检查 {@code sys_user_role} 是否还有关联——
     * 有用户在用这个角色时删除，会导致这些用户失去对应权限。</p>
     */
    @TableLogic
    private Integer deleted;
}
