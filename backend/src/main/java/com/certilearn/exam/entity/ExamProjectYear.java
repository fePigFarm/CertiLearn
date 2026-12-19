package com.certilearn.exam.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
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
 * 项目考试年度，对应表 {@code exam_project_year}。
 *
 * <h3>与 {@link ExamProject} 的关系</h3>
 * <p>从属关系：一个考试项目下有多个年度，一个年度只属于一个项目。
 * 通过 {@code projectId} 关联，属于「子表」。</p>
 *
 * <h3>为什么唯一约束是复合的</h3>
 * <p>表上 {@code uk_project_year(project_id, exam_year, active_unique)} 只约束有效记录：
 * <b>同一项目同年度只能有一条未删除记录</b>，已删除历史不占用年度。</p>
 *
 * <p>这一点决定了业务校验的写法：查重时必须同时按 {@code projectId}
 * 和 {@code examYear} 过滤，只按 {@code examYear} 查会把其他项目的数据误判为重复。</p>
 *
 * <h3>一个年度记录带哪些信息</h3>
 * <table border="1">
 *   <caption>字段的业务含义</caption>
 *   <tr><th>字段</th><th>含义</th><th>与 {@code project.mainYear} 的区别</th></tr>
 *   <tr><td>{@code examYear}</td><td>这条记录对应哪一年</td>
 *       <td>这是事实；{@code project.mainYear} 是运营指定的展示偏好</td></tr>
 *   <tr><td>{@code enrollmentStatus}</td><td>报名阶段</td><td rowspan="2">这两个是年度的属性</td></tr>
 *   <tr><td>{@code displayStatus}</td><td>是否对学员可见</td></tr>
 * </table>
 */
@Data
@TableName("exam_project_year")
public class ExamProjectYear implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 项目考试年度ID */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 所属考试项目ID，指向 {@code exam_project.id}。
     *
     * <p>业务上必填。表上 {@code NOT NULL}，但应用层仍要单独校验「项目是否存在」——
     * 数据库不建物理外键，孤立的 {@code project_id} 是能插进去的。</p>
     */
    private Long projectId;

    /** 考试年度，如 2026。与 {@code projectId} 组合唯一 */
    private Integer examYear;

    /** 报名状态：NOT_STARTED-未开始，IN_PROGRESS-进行中，FINISHED-已结束 */
    private String enrollmentStatus;

    /** PUT 全量表单语义：null 表示清空，只对该可选字段放开空值更新。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String description;

    /** 展示状态：ENABLED-展示，DISABLED-隐藏 */
    private String displayStatus;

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

    /** 逻辑删除标记：0-未删除，1-已删除 */
    @TableLogic
    private Integer deleted;
}
