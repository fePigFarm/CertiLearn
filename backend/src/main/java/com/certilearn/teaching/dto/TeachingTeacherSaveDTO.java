package com.certilearn.teaching.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 讲师新增 / 修改的请求参数。
 *
 * <h3>字段说明</h3>
 * <table border="1">
 *   <tr><th>字段</th><th>必填</th><th>说明</th></tr>
 *   <tr><td>{@code name}</td><td>是</td><td>讲师姓名</td></tr>
 *   <tr><td>{@code cooperationType}</td><td>是</td><td>INTERNAL / EXTERNAL</td></tr>
 *   <tr><td>{@code introduction}</td><td>否</td><td>简介，最长 1000 字</td></tr>
 *   <tr><td>{@code expertise}</td><td>否</td><td>擅长领域，最长 200 字</td></tr>
 *   <tr><td>{@code status}</td><td>是</td><td>ENABLED / DISABLED</td></tr>
 * </table>
 *
 * <h3>为什么 {@code id} 存在但不是必填</h3>
 * <p>新增时不需要，修改时以路径里的 id 为准。保留这个字段只是为了
 * 前端把整个表单对象原样回传时不报错——Service 会忽略它。</p>
 *
 * <h3>为什么没有 {@code avatar}</h3>
 * <p>当前表结构里没有讲师头像字段。头像能力已经做在 {@code sys_user} 上，
 * 讲师如需头像，后续单独加字段与迁移，不复用用户的头像接口——
 * 两者是不同的实体，权限边界也不同。</p>
 */
@Data
public class TeachingTeacherSaveDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 兼容前端回传；新增/修改均忽略，以生成 ID 或路径 ID 为准 */
    private Long id;

    /** 讲师姓名 */
    @NotBlank(message = "讲师姓名不能为空")
    @Size(max = 50, message = "讲师姓名不能超过 50 个字符")
    private String name;

    /**
     * 合作类型：INTERNAL-自营，EXTERNAL-外部合作。
     *
     * <p>取值合法性由 Service 用 {@code CooperationType.isValid} 校验，
     * 这里只限制长度——用 {@code @Pattern} 会把枚举清单抄第二遍。</p>
     */
    @NotBlank(message = "合作类型不能为空")
    @Size(max = 20, message = "合作类型长度不能超过 20 个字符")
    private String cooperationType;

    /** 讲师简介 */
    @Size(max = 1000, message = "讲师简介不能超过 1000 个字符")
    private String introduction;

    /** 擅长领域 */
    @Size(max = 200, message = "擅长领域不能超过 200 个字符")
    private String expertise;

    /**
     * 状态：ENABLED / DISABLED。
     *
     * <p>取值合法性由 Service 用 {@code DisplayStatus.isValid} 校验。</p>
     */
    @NotBlank(message = "状态不能为空")
    @Size(max = 20, message = "状态长度不能超过 20 个字符")
    private String status;
}
