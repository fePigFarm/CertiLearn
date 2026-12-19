package com.certilearn.exam.entity;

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
 * 专业方向，对应表 {@code exam_specialty}（原型 T06）。
 *
 * <h3>它在业务链的哪一层</h3>
 * <pre>
 * exam_project（一级建造师）
 *   └── exam_project_year（2026）
 *         └── exam_year_subject（专业工程管理与实务）   ← 必须是"专业科目"
 *               └── exam_specialty（建筑工程 / 市政公用工程 …）  ← 本类
 * </pre>
 *
 * <p>一级建造师的「专业工程管理与实务」是一门课，但考生还要选具体专业：
 * 建筑工程、市政公用工程、机电工程等。每张证书只能报一个专业，
 * 所以专业是<b>报考与选课的最小粒度</b>。</p>
 *
 * <h3>为什么必须是叶子节点</h3>
 * <p>课程版本（{@code teaching_course_version}）关联的是「年度科目」而不是专业。
 * 也就是说，专业的下一层没有业务表引用它。这带来一个好处：
 * <b>删除专业不需要做引用保护</b>，因为它不会产生孤儿数据。</p>
 *
 * <p>反过来说，如果将来要做「按专业区分的课程版本」，这个假设就变了，
 * 届时必须补上引用检查。</p>
 *
 * <h3>为什么只有专业科目才能挂专业</h3>
 * <p>公共科目（建设工程经济、法规）所有考生都要考，不存在"选哪个方向"的问题。
 * 如果把专业挂到公共课上，会出现「建设工程经济 · 建筑工程」这种荒谬组合，
 * 而且列表里会误导运营。所以 Service 必须校验父级年度科目的
 * {@code is_specialty = true}。</p>
 *
 * <p>原型 T06 的下拉框也印证了这点 —— 候选列表被过滤成
 * {@code registry().annual.filter(a =&gt; a.type === "专业科目")}。</p>
 */
@Data
@TableName("exam_specialty")
public class ExamSpecialty implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 专业ID */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 所属年度科目ID，指向 {@code exam_year_subject.id}。
     *
     * <p>必填。业务上还要求这个年度科目是<b>专业科目</b>，
     * 数据库无法表达（要跨表读 {@code is_specialty}），由 Service 校验。</p>
     */
    private Long yearSubjectId;

    /** 专业名称，如：建筑工程 */
    private String name;

    /**
     * 专业编码，如 {@code BUILDING}。<b>同一科目内唯一</b>，
     * 对应 {@code uk_subject_code(year_subject_id, code)}。
     *
     * <p><b>可为空</b>。MySQL 唯一索引允许多个 NULL，所以多个无编码专业互不冲突。</p>
     *
     * <p>查重时必须同时按 {@code yearSubjectId} 过滤，否则会把其他科目下的
     * 同编码误判为重复。</p>
     */
    private String code;

    /**
     * 展示状态：{@code ENABLED} 启用 / {@code DISABLED} 停用。
     *
     * <p>复用 {@link com.certilearn.exam.enums.DisplayStatus}，取值和语义与
     * 项目、年度、科目、年度科目完全一致。</p>
     */
    private String status;

    /** 创建人，指向 {@code sys_user.id}。接入登录后由 MetaObjectHandler 填充 */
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
     * <p>标了 {@code @TableLogic} 后，{@code deleteById} 会改写成
     * {@code UPDATE ... SET deleted = 1}，BaseMapper 的查询自动追加 {@code deleted = 0}。
     * 手写 SQL 不受管辖，必须自己写条件。</p>
     */
    @TableLogic
    private Integer deleted;
}
