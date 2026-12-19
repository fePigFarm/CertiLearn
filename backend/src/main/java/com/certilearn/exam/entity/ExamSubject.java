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
 * 考试科目，对应表 {@code exam_subject}。
 *
 * <h3>它为什么挂在项目下，而不是年度下</h3>
 * <p>科目是<b>长期存在的业务概念</b>：「建设工程经济」这门科目本身不会因为换了一年就消失。
 * 年度只表示「今年考不考、叫什么名字」，这层关系由 {@code exam_year_subject} 承载。</p>
 *
 * <pre>
 * exam_project（一级建造师）
 *   ├── exam_project_year（2025、2026 …）      ← 年度
 *   └── exam_subject（建设工程经济、法规 …）    ← 科目（长期档案）
 *
 * exam_year_subject（年度科目）
 *   把上面两者连起来：2026 年度 考 建设工程经济
 *   并保存当年的名称快照，官方改名时历史年度不受影响
 * </pre>
 *
 * <h3>为什么科目要有「年度科目」这一层，而不是直接挂年度</h3>
 * <p>如果科目直接属于年度，那么 2025 和 2026 会各存一份「建设工程经济」，
 * 改名时要改多处、统计课程覆盖时要跨年度去重。分开之后：</p>
 * <ul>
 *   <li>科目改名 → 只改这一处</li>
 *   <li>历史年度的名称 → 由 {@code exam_year_subject.name_snapshot} 保持不变</li>
 *   <li>课程版本关联 → 关联年度科目，天然带上「哪一年的哪门科目」语义</li>
 * </ul>
 */
@Data
@TableName("exam_subject")
public class ExamSubject implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 考试科目ID */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 所属考试项目ID，指向 {@code exam_project.id}。
     *
     * <p>必填。表上没建物理外键，所以孤立 ID 也能插进去，
     * 应用层必须单独校验「项目是否存在且未删除」。</p>
     */
    private Long projectId;

    /** 科目名称，如：建设工程经济 */
    private String name;

    /**
     * 科目编码，如 {@code JZJJ}。<b>同一项目内唯一</b>，对应 {@code uk_project_code(project_id, code)}。
     *
     * <p><b>可为空</b>，这和项目编码的设计一致：不是每个科目都需要编码，
     * 运营可能只想填个名称。MySQL 唯一索引允许多个 NULL，所以多个无编码科目互不冲突。</p>
     *
     * <p>要注意的是：查重时条件里必须带上 {@code projectId}，
     * 否则「项目A 有 JZJJ」会把「项目B 也想有 JZJJ」误判成重复。</p>
     */
    private String code;

    /**
     * 科目描述。
     *
     * <p>用 {@code FieldStrategy.ALWAYS} 让 null 也能写进数据库 —— 支持「清空描述」。
     * 若沿用默认策略，null 会被跳过，运营把描述删掉后会发现旧文字还在。</p>
     */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String description;

    /**
     * 展示状态：{@code ENABLED} 启用 / {@code DISABLED} 停用。
     *
     * <p>复用 {@link com.certilearn.exam.enums.DisplayStatus}，而不是新建一个枚举：
     * 取值和语义（是否对外可见/可用）与项目、年度完全一致。</p>
     *
     * <p>注意字段名是 {@code status}，而年度表叫 {@code display_status}。
     * 这是历史建表的差异，不是笔误 —— 写 SQL 和 XML 时要按各自的列名来。</p>
     */
    private String status;

    /** 创建人，指向 {@code sys_user.id}。接入登录后由 MetaObjectHandler 自动填充 */
    @TableField(fill = FieldFill.INSERT)
    private Long createdBy;

    /** 更新人，指向 {@code sys_user.id} */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updatedBy;

    /** 创建时间，由数据库默认值填充，应用无需赋值 */
    private LocalDateTime createdAt;

    /** 更新时间，由数据库 {@code ON UPDATE CURRENT_TIMESTAMP} 维护 */
    private LocalDateTime updatedAt;

    /**
     * 逻辑删除标记：0-未删除，1-已删除。
     *
     * <p>标了 {@code @TableLogic} 后，{@code deleteById} 会改写成
     * {@code UPDATE ... SET deleted = 1}，所有 BaseMapper 查询自动追加 {@code deleted = 0}。
     * <b>手写 SQL 不受这个机制管辖，必须自己写条件。</b></p>
     */
    @TableLogic
    private Integer deleted;
}
