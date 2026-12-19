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
 * 年度科目，对应表 {@code exam_year_subject}。
 *
 * <h3>它解决什么问题：把「哪一年」和「哪门课」连起来</h3>
 * <pre>
 * exam_project_year（2026 年度）        exam_subject（建设工程经济）
 *           │                                     │
 *           └──────── exam_year_subject ──────────┘
 *                         + name_snapshot
 * </pre>
 *
 * <p>这是一张<b>关联表</b>，但它不是纯粹的「多对多关系表」，因为它还带了自己的业务属性：
 * 当年叫法（{@code nameSnapshot}）、排序、分类、说明、展示状态。
 * 所以它有独立主键和自己的生命周期，而不是复合主键的中间表。</p>
 *
 * <h3>为什么必须存 {@code nameSnapshot}</h3>
 * <p>官方可能给科目改名。如果年度科目只靠 {@code subjectId} 关联，
 * 那么科目一改名，2024、2025 年的历史记录会跟着变成新名字——历史就失真了。</p>
 *
 * <p>存快照之后：</p>
 * <ul>
 *   <li>科目改名 → 只影响之后新建的年度科目</li>
 *   <li>历史年度 → 保持当年显示的名称</li>
 * </ul>
 *
 * <p>新建年度科目时通常把 {@code exam_subject.name} 直接复制进 {@code nameSnapshot}，
 * 之后两者可以独立演进。这也是订单里保存商品快照的同一个思路。</p>
 *
 * <h3>为什么需要「年度科目」这一层，而不是让课程直接关联科目</h3>
 * <p>课程内容是分年度的：2026 年的教材、课时和 2025 年不同。
 * 如果课程版本直接关联 {@code exam_subject}，就无法表达「这个版本适用于 2026 年」。
 * 关联年度科目后，课程版本天然带上「哪一年的哪门课」的语义。</p>
 *
 * <h3>两个「唯一」相关的约束</h3>
 * <table border="1">
 *   <caption>表上的索引与业务含义</caption>
 *   <tr><th>索引</th><th>业务含义</th></tr>
 *   <tr><td>{@code uk_year_subject(project_year_id, subject_id)}</td>
 *       <td>同一年的同一门课只能挂一次，防止运营重复添加</td></tr>
 *   <tr><td>{@code idx_subject_id(subject_id)}</td>
 *       <td>反向查询用：某科目被哪些年度引用（删除科目前的引用检查）</td></tr>
 * </table>
 */
@Data
@TableName("exam_year_subject")
public class ExamYearSubject implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 年度科目ID */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 所属项目考试年度ID，指向 {@code exam_project_year.id}。
     *
     * <p>必填。表上没有物理外键，孤立 ID 能插进去，需要应用层校验。</p>
     */
    private Long projectYearId;

    /**
     * 关联的基础科目ID，指向 {@code exam_subject.id}。
     *
     * <p>必填。<b>业务上还有一个隐含约束</b>：这个科目必须与
     * {@code projectYearId} 对应的年度属于<b>同一个项目</b>。
     * 数据库层面无法表达这种「跨两张表的同项目」约束，只能由 Service 校验。</p>
     *
     * <p>原型 T05 的校验规则原文：「年度和考试科目须属于同一项目」。</p>
     */
    private Long subjectId;

    /**
     * 当年科目名称快照。
     *
     * <p>创建时从 {@code exam_subject.name} 复制过来，之后独立存在。
     * 这样科目将来改名，不会改变历史年度显示的名称。</p>
     *
     * <p>不要用 {@code subject.name} 去覆盖它 —— 那等于放弃了快照的意义。</p>
     */
    private String nameSnapshot;

    /** 排序值，越小越靠前。同一年的科目按此排序展示 */
    private Integer sort;

    /**
     * 科目分类：{@code true} 专业科目，{@code false} 公共科目。
     *
     * <p><b>这个字段替代了原型里的「必考科目」。</b>原因是职业资格考试的所有科目
     * 本来就是必考的——不打算考过就不会买课，所以原型那个复选框在数据里恒为
     * {@code true}，从未表达有效信息。真正需要区分的是公共课与专业课：</p>
     *
     * <pre>
     * 一级建造师
     *   ├── 建设工程经济      公共科目
     *   ├── 建设工程法规      公共科目
     *   ├── 建设工程项目管理   公共科目
     *   └── 专业工程管理与实务 专业科目 ← 还要继续选专业方向（建筑/市政/机电…）
     * </pre>
     *
     * <p>专业科目才会在下一层挂 {@code exam_specialty}（专业方向）。
     * 原型 T06 的候选列表也过滤掉了非专业科目。</p>
     *
     * <p>字段类型用 {@code Boolean} 而不是 {@code Integer}：列是 {@code tinyint(1)}，
     * MySQL Connector/J 默认（{@code tinyInt1isBit=true}）会把它映射成布尔。</p>
     */
    private Boolean isSpecialty;

    /**
     * 本年度科目说明。
     *
     * <p>用 {@code FieldStrategy.ALWAYS} 支持「清空」——传 null 就是把说明删掉。
     * 因此调用方必须遵守「全量提交」约定，不能只传想改的字段。</p>
     */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String description;

    /** 展示状态：ENABLED 启用 / DISABLED 停用。复用 DisplayStatus 枚举 */
    private String status;

    /** 创建人，指向 {@code sys_user.id}。接入登录后由 MetaObjectHandler 填充 */
    @TableField(fill = FieldFill.INSERT)
    private Long createdBy;

    /** 更新人，指向 {@code sys_user.id} */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updatedBy;

    /** 创建时间，由数据库默认值填充 */
    private LocalDateTime createdAt;

    /** 更新时间，由数据库 ON UPDATE CURRENT_TIMESTAMP 维护 */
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
