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
 * 后台用户，对应表 {@code sys_user}。
 *
 * <p>字段与表列一一对应，顺序与建表语句保持一致，便于对照检查是否遗漏。</p>
 *
 * <p><b>注意与学员账号的区分</b>：本表是后台运营/管理人员账号，
 * 学员账号是另一张表 {@code learning_student}，两者完全独立，
 * 不共用账号体系，也不互相登录。</p>
 */
@Data
@TableName("sys_user")
public class SysUser implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 后台用户ID */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 登录账号，业务唯一 */
    private String username;

    /**
     * 密码哈希，不存明文。
     *
     * <p>由 {@code BCryptPasswordEncoder.encode()} 生成，固定 60 字符，
     * 形如 {@code $2a$10$...}。盐已编码在这串字符串内部，表中无需额外的 salt 列。</p>
     *
     * <p><b>校验时必须用 {@code passwordEncoder.matches(明文, 本字段)}</b>，
     * 不能 encode 后再用 equals 比较——每次编码的盐不同，结果永远不相等。</p>
     */
    private String passwordHash;

    /** 昵称 / 显示名 */
    private String nickname;

    /** 手机号 */
    private String phone;

    /** 邮箱 */
    private String email;

    /**
     * 头像相对路径，如 {@code avatar/2026/12/7f3a9c1e2b4d.jpg}。
     *
     * <p><b>存相对路径而不是完整 URL</b>：换服务器、换域名、换存储（本地→OSS）时，
     * 完整 URL 全部失效。前缀由后端按环境拼，数据库里只描述「文件在哪」。</p>
     *
     * <p>允许为 {@code null}（存量用户没有头像），前端据此显示默认头像。
     * 不用空字符串：{@code NULL} 和 {@code ''} 语义不同，会让前端判断多一层。</p>
     */
    private String avatar;

    /**
     * 账号状态：ENABLED-正常，DISABLED-禁用。
     *
     * <p>登录时必须校验此字段。禁用账号的正确行为是「拒绝登录」，
     * 而不是「允许登录但功能受限」。</p>
     *
     * <p>对于已经登录的用户，禁用后要立即生效，靠的是 Redis 中会话的存在性判断，
     * 而不是仅凭 JWT 是否有效——JWT 签发后无法主动作废。</p>
     */
    private String status;

    /** 最近登录时间。登录成功时更新 */
    private LocalDateTime lastLoginAt;

    /** 创建人，指向 {@code sys_user.id} */
    @TableField(fill = FieldFill.INSERT)
    private Long createdBy;

    /** 更新人，指向 {@code sys_user.id} */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updatedBy;

    /** 创建时间，由数据库默认值填充 */
    private LocalDateTime createdAt;

    /** 更新时间，由数据库 ON UPDATE 维护 */
    private LocalDateTime updatedAt;

    /**
     * 逻辑删除标记：0-未删除，1-已删除。
     *
     * <p>标 {@code @TableLogic} 后，{@code deleteById} 会被翻译成
     * {@code UPDATE ... SET deleted = 1}，且所有查询自动追加 {@code deleted = 0}。
     * 全局配置已按字段名识别，显式标注是为了读代码时一眼可见。</p>
     */
    @TableLogic
    private Integer deleted;
}
