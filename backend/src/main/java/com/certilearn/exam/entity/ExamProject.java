package com.certilearn.exam.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 考试项目，对应表 {@code exam_project}。
 *
 * <p>字段与表列一一对应，顺序与建表语句保持一致，便于对照检查是否遗漏。
 * 内部字段（{@code deleted}、{@code createdBy}、{@code updatedBy}）不对外暴露，
 * 需要返回给前端时由 VO 裁剪。</p>
 *
 * <p>关于自动填充：{@code created_at} / {@code updated_at} 目前依赖数据库的
 * {@code DEFAULT CURRENT_TIMESTAMP(3)} 与 {@code ON UPDATE}，应用层不重复填充。
 * 若后续出现"插入后立刻需要读取创建时间"的场景，再引入
 * {@code @TableField(fill = FieldFill.INSERT)} 配合 {@code MetaObjectHandler}。</p>
 */
@Data
@TableName("exam_project")
public class ExamProject implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 考试项目ID */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 考试项目名称，如：一级建造师 */
    private String name;

    /** 考试项目编码，业务唯一；可为空 */
    private String code;

    /** 考试项目描述 */
    private String description;

    /**
     * 主推年度，如 2026。
     *
     * <p><b>这是营销 / 展示语义，不是考试语义。</b>它表示「运营希望用户以为这是哪一年度的内容」，
     * 而培训课程内容可能多年复用同一套教材，并不严格对应某个考试年度。因此本字段
     * <b>不指向</b> {@code exam_project_year.id}，只存年份值。</p>
     *
     * <p>用户实际能学到什么内容，由课程版本通过 {@code teaching_course_version_subject}
     * 关联到年度科目后决定，与本字段无关。同一个课程版本可同时挂在多个年度的科目下，
     * 教材未变时无需复制内容，只增加关联记录。</p>
     *
     * <p>取值约束：只能选择本项目已有的年度（原型 T02）。允许为空，为空表示未设置，
     * 由前端按「报名中 &gt; 最近未来年度 &gt; 最近过去年度」兜底。若所指年度已被删除，
     * 按原型 S02 规则处理：说明不可见，并提供其他可见年度入口。</p>
     *
     * <p>不存年度记录 ID 的原因：{@code exam_project_year} 上有
     * {@code uk_project_year(project_id, exam_year)} 唯一约束，同一项目同一年度只有一条记录，
     * 因此「年份值」足以唯一定位，且不会误选到其他项目的年度，也不产生循环引用。
     * 更重要的是，培训课程与考试批次解耦，不存在「同年多批次需要精确指向」的场景，
     * 用关联 ID 属于过度设计。</p>
     */
    private Integer mainYear;

    /** 排序值，越小越靠前 */
    private Integer sort;

    /** 展示状态：ENABLED-启用，DISABLED-停用 */
    private String status;

    /** 创建人，指向 {@code sys_user.id} */
    private Long createdBy;

    /** 更新人，指向 {@code sys_user.id} */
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
