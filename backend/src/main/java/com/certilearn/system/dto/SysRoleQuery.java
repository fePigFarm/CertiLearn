package com.certilearn.system.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

import java.io.Serializable;

/**
 * 角色列表的查询条件。
 */
@Data
public class SysRoleQuery implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 页码，从 1 开始 */
    @Min(value = 1, message = "页码不能小于 1")
    private Long pageNum = 1L;

    /** 每页条数。角色数量通常不多，默认给 10 够用 */
    @Min(value = 1, message = "每页条数不能小于 1")
    @Max(value = 100, message = "每页条数不能超过 100")
    private Long pageSize = 10L;

    /**
     * 关键字，同时匹配角色名称与编码（模糊查询）。
     *
     * <p>两种搜法都有实际用途：</p>
     * <ul>
     *   <li>搜「管理员」→ 按名称，管理员不知道编码时用</li>
     *   <li>搜「ROLE_ADMIN」→ 按编码，排查问题时用</li>
     * </ul>
     */
    private String keyword;

    /**
     * 状态：ENABLED / DISABLED。
     *
     * <p>筛选「停用的角色」是常见需求——清理时想知道哪些角色已经不用了。</p>
     */
    private String status;
}
