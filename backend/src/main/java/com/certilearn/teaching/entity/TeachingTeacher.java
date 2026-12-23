package com.certilearn.teaching.entity;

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
 * 讲师，对应表 {@code teaching_teacher}。
 *
 * <h3>它在业务链的哪一层</h3>
 * <pre>
 * teaching_teacher（讲师）              ← 本类，教学体系的起点
 *   └── teaching_course（课程）
 *         └── teaching_course_version（课程版本）
 *               └── teaching_chapter（章节）
 *                     └── teaching_lesson（课时）
 *                           └── teaching_video_resource（视频）
 * </pre>
 *
 * <p><b>讲师是这条链唯一没有上游依赖的表</b>，所以它是教学体系的第一站。
 * 其他表都要引用前面的表，只有它可以从零开始建数据。</p>
 *
 * <h3>与 {@code sys_user} 的关系</h3>
 * <p>讲师<b>不是</b>后台账号。讲师是业务资料（用于课程展示、招生宣传），
 * 后台账号是系统使用者（用于登录、鉴权）。两者完全独立：</p>
 * <ul>
 *   <li>一个讲师可能从不登录系统</li>
 *   <li>一个运营账号可能同时是讲师，但两张表不会互相关联</li>
 * </ul>
 *
 * <h3>{@code cooperation_type} 为什么重要</h3>
 * <p>自营与外部合作讲师在结算、版权、内容审核上流程完全不同。
 * 这个字段会一路带到课程层（{@code teaching_course.source_type}），
 * 用于区分「这门课是我们的还是合作方的」。</p>
 */
@Data
@TableName("teaching_teacher")
public class TeachingTeacher implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 讲师ID */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 讲师姓名。
     *
     * <p><b>不设唯一索引</b>：现实中确实会有同名讲师，强制唯一会让运营无法录入。
     * 重名靠列表里的其他字段（合作类型、擅长领域）区分。</p>
     */
    private String name;

    /**
     * 合作类型：{@code INTERNAL} 自营 / {@code EXTERNAL} 外部合作。
     *
     * <p>影响后续课程的来源标识与结算方式，是本表最重要的业务分类字段。</p>
     */
    private String cooperationType;

    /**
     * 讲师简介。
     *
     * <p>列类型是 {@code varchar(1000)}，不是 text——简介长度有限，
     * 过长会挤占列表页版面。</p>
     */
    private String introduction;

    /**
     * 擅长领域，如「一级建造师·建筑工程」。
     *
     * <p>与 {@link #introduction} 分开：简介是一段话，擅长领域是标签式的短文本，
     * 前端展示位置和方式都不同。</p>
     */
    private String expertise;

    /**
     * 状态：{@code ENABLED} 启用 / {@code DISABLED} 停用。
     *
     * <p>停用的讲师不能再被新课程选用，但已关联的课程不受影响
     * （否则停用一个讲师会让一批在线课程下架）。</p>
     */
    private String status;

    /** 创建人，指向 {@code sys_user.id}。由 {@code AuditMetaObjectHandler} 填充 */
    @TableField(fill = FieldFill.INSERT)
    private Long createdBy;

    /** 更新人，指向 {@code sys_user.id} */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updatedBy;

    /** 创建时间，由数据库默认值填充 */
    private LocalDateTime createdAt;

    /** 更新时间，由数据库 {@code ON UPDATE CURRENT_TIMESTAMP} 维护 */
    private LocalDateTime updatedAt;

    /**
     * 逻辑删除标记：0 未删除，1 已删除。
     *
     * <p>删除前必须检查是否被课程引用——讲师是业务链的源头，
     * 删掉会让下游课程变成孤儿数据。</p>
     */
    @TableLogic
    private Integer deleted;
}
