package com.certilearn.system.vo;

import com.certilearn.common.jackson.JsonLongToString;
import lombok.Data;

import java.io.Serializable;

/**
 * 权限管理列表的响应数据。
 *
 * <p>权限通常由开发在代码和种子数据里定义，管理端一般只做「查看」和「授给角色」，
 * 不做增删改——改权限码会让已写好的 {@code @PreAuthorize} 失效。</p>
 *
 * <p>但为了完整性，仍提供 CRUD 接口。实际使用时前端可隐藏编辑按钮。</p>
 */
@Data
public class SysPermissionAdminVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 权限ID */
    @JsonLongToString
    private Long id;

    /** 父权限ID */
    @JsonLongToString
    private Long parentId;

    /** 权限名称 */
    private String name;

    /** 权限编码，如 {@code exam:project:add} */
    private String code;

    /** 权限类型：MENU / BUTTON / API */
    private String type;

    /** 菜单路由或接口路径 */
    private String path;

    /** 排序值 */
    private Integer sort;

    /** 状态 */
    private String status;

    /** 被多少个角色使用 */
    private Long roleCount;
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
