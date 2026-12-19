package com.certilearn.system.vo;

import com.certilearn.common.jackson.JsonLongToString;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 用户管理列表 / 详情的响应数据。
 *
 * <p><b>不返回 {@code passwordHash}</b>：即使是管理端，也没有任何场景需要看到密码哈希。
 * 返回它只会增加泄露风险。</p>
 */
@Data
public class SysUserAdminVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 用户ID。雪花ID 转字符串，避免前端精度丢失 */
    @JsonLongToString
    private Long id;

    /** 登录账号 */
    private String username;

    /** 昵称 */
    private String nickname;

    /** 手机号 */
    private String phone;

    /** 邮箱 */
    private String email;

    /** 状态：ENABLED / DISABLED */
    private String status;

    /** 最近登录时间 */
    private LocalDateTime lastLoginAt;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /**
     * 已分配的角色ID列表。
     *
     * <p>前端编辑用户时，用它回显角色多选框的选中状态。</p>
     */
    private List<Long> roleIds;

    /**
     * 已分配的角色名称列表。
     *
     * <p>列表页展示用，避免前端拿到 roleIds 后还要自己查一遍角色表。</p>
     */
    private List<String> roleNames;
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
