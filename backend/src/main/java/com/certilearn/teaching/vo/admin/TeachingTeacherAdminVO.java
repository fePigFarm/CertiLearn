package com.certilearn.teaching.vo.admin;

import com.certilearn.common.jackson.JsonLongToString;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 讲师视图对象 —— <b>管理端专用</b>。
 *
 * <h3>为什么不直接返回实体</h3>
 * <ul>
 *   <li>雪花ID 是 19 位，超出 JS 安全整数范围，必须转字符串</li>
 *   <li>{@code deleted} 等内部字段不该暴露</li>
 *   <li>{@code createdBy} 只是 ID，列表页要显示姓名，需要额外解析</li>
 * </ul>
 */
@Data
public class TeachingTeacherAdminVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 讲师ID */
    @JsonLongToString
    private Long id;

    /** 讲师姓名 */
    private String name;

    /** 合作类型：INTERNAL / EXTERNAL */
    private String cooperationType;

    /** 讲师简介 */
    private String introduction;

    /** 擅长领域 */
    private String expertise;

    /** 状态：ENABLED / DISABLED */
    private String status;

    /**
     * 引用该讲师的课程数量。
     *
     * <p><b>为什么列表里要显示这个数字</b>：运营在删除讲师前需要知道
     * 「删了会影响多少课程」。没有这个数字，只能点删除试一下，
     * 被拒绝后再去查——体验差且容易误操作。</p>
     *
     * <p>实现上用一次分组统计拿到当前页所有讲师的计数，
     * 不是逐条查询（避免 N+1）。</p>
     */
    private Long courseCount;

    /** 创建人ID */
    @JsonLongToString
    private Long createdBy;

    /** 更新人ID */
    @JsonLongToString
    private Long updatedBy;

    /** 创建人显示名：昵称优先，为空时用账号；用户已删除时为 null */
    private String createdByName;

    /** 更新人显示名：昵称优先，为空时用账号；用户已删除时为 null */
    private String updatedByName;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 更新时间 */
    private LocalDateTime updatedAt;
}
