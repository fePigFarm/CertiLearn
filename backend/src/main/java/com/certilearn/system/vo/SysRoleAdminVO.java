package com.certilearn.system.vo;

import com.certilearn.common.jackson.JsonLongToString;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 角色管理列表 / 详情的响应数据。
 */
@Data
public class SysRoleAdminVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 角色ID */
    @JsonLongToString
    private Long id;

    /** 角色名称 */
    private String name;

    /** 角色编码 */
    private String code;

    /** 角色说明 */
    private String description;

    /** 状态 */
    private String status;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 已分配的权限ID列表，用于回显权限勾选状态 */
    private List<Long> permissionIds;

    /**
     * 使用该角色的用户数。
     *
     * <p>用于删除前的提示：「该角色下有 3 个用户，删除后他们将失去对应权限」。</p>
     */
    private Long userCount;
    /** 创建人ID，指向 {@code sys_user.id} */
    @JsonLongToString
    private Long createdBy;

    /** 创建人显示名：昵称优先，为空时用账号；用户已删除时为 null */
    private String createdByName;

    /** 更新人ID，指向 {@code sys_user.id} */
    @JsonLongToString
    private Long updatedBy;

    /** 更新人显示名：昵称优先，为空时用账号；用户已删除时为 null */
    private String updatedByName;

}
