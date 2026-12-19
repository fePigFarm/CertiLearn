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
 * 权限，对应表 {@code sys_permission}。
 *
 * <p>一条记录代表「一个可被授予的能力」，{@code code} 是它的唯一标识，
 * 形如 {@code exam:project:add}。</p>
 *
 * <h3>{@code type} 的三个取值</h3>
 * <table border="1">
 *   <caption>权限类型的用途与检查方</caption>
 *   <tr><th>值</th><th>用途</th><th>谁检查</th></tr>
 *   <tr><td>MENU</td><td>侧边栏菜单项</td><td>前端</td></tr>
 *   <tr><td>BUTTON</td><td>页面按钮显隐</td><td>前端</td></tr>
 *   <tr><td>API</td><td>后端接口</td><td>后端 {@code @PreAuthorize}</td></tr>
 * </table>
 *
 * <p><b>{@code type} 是单选字段</b>，一条记录只能是一个值。它表示「这个权限在界面上
 * 归哪一类」，不是「它在几个层面生效」。同一个能力在前端控制按钮、在后端控制接口，
 * 用的是同一个 {@code code}——因为它们是同一个能力，只是在不同层面被检查。</p>
 *
 * <p>前端判断按钮显隐时不读 {@code type}，只判断 {@code code} 在不在权限列表里。</p>
 *
 * <h3>为什么权限通常是只读数据</h3>
 * <p>{@code code} 被硬编码在后端注解里：{@code @PreAuthorize("hasAuthority('exam:project:add')")}。
 * 运营在界面上改 {@code code} 不会同步修改代码里的注解，结果是「数据库里有但代码不认」。</p>
 *
 * <p>所以权限应当随代码发布而变更，管理界面只提供查看和分配。</p>
 */
@Data
@TableName("sys_permission")
public class SysPermission implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 权限ID */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 父权限ID，用于构成菜单树。顶级为 null。
     *
     * <p>当前所有权限都是顶级（null），因为还没有做多级菜单。
     * 将来若要做「考试管理 → 项目管理 → 新增项目」这样的三层菜单，
     * 由 {@code parent_id} 串起来。</p>
     */
    private Long parentId;

    /** 权限名称，如「新增考试项目」 */
    private String name;

    /** 权限编码，业务唯一，如 {@code exam:project:add}。数据库有 uk_code 唯一索引 */
    private String code;

    /** 权限类型：MENU / BUTTON / API */
    private String type;

    /** 菜单路由或接口路径，如 {@code /exam/projects} */
    private String path;

    /** 排序值，越小越靠前 */
    private Integer sort;

    /** 状态：ENABLED-启用，DISABLED-停用。停用的权限不参与鉴权 */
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
     * <p>标 {@code @TableLogic} 后，{@code deleteById} 被翻译成
     * {@code UPDATE ... SET deleted = 1}，且所有查询自动追加 {@code deleted = 0}。</p>
     *
     * <p><b>注意</b>：这个自动过滤只对 {@link com.baomidou.mybatisplus.core.mapper.BaseMapper}
     * 的内置方法生效。手写 SQL（XML 或注解）必须自己加 {@code deleted = 0}。</p>
     */
    @TableLogic
    private Integer deleted;
}
