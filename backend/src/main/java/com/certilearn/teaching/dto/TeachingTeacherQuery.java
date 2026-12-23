package com.certilearn.teaching.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 讲师列表的查询条件。
 *
 * <h3>为什么讲师也需要分页</h3>
 * <p>初期讲师可能只有十几个。但讲师数量会随课程增长，而且运营会需要
 * 「按合作类型筛选」「按姓名搜索」这类操作。分页 + 筛选是列表页的
 * 通用形态，与其他模块保持一致，不必为了「现在数据少」而特殊处理。</p>
 */
@Data
public class TeachingTeacherQuery implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 页码，从 1 开始 */
    @NotNull(message = "页码不能为空")
    @Min(value = 1, message = "页码不能小于 1")
    private Long pageNum = 1L;

    /** 每页条数，上限 100 */
    @NotNull(message = "每页条数不能为空")
    @Min(value = 1, message = "每页条数不能小于 1")
    @Max(value = 100, message = "每页条数不能超过 100")
    private Long pageSize = 10L;

    /**
     * 关键字，同时匹配讲师姓名与擅长领域（模糊）。
     *
     * <p>为什么匹配擅长领域：运营找讲师时常记得「那个教建筑的」，
     * 而不记得姓名。多一个匹配维度成本很低。</p>
     *
     * <p>实现时必须用 {@code and(w -> ...)} 包住 OR，
     * 否则其他筛选条件会被 OR 绕过。</p>
     */
    @Size(max = 100, message = "关键字不能超过 100 个字符")
    private String keyword;

    /** 按合作类型筛选：INTERNAL / EXTERNAL，为空表示不限 */
    private String cooperationType;

    /** 按状态筛选：ENABLED / DISABLED，为空表示不限 */
    private String status;
}
