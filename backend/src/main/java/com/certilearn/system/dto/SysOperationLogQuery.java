package com.certilearn.system.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 操作日志的查询条件。
 *
 * <h3>为什么查询条件单独建类，不直接用实体</h3>
 * <table border="1">
 *   <tr><th>差异</th><th>说明</th></tr>
 *   <tr><td>分页</td><td>查询需要，实体没有这个概念</td></tr>
 *   <tr><td>时间范围</td><td>查询用 {@code startTime} + {@code endTime} 两个字段，
 *       实体只有一个 {@code createdAt}</td></tr>
 *   <tr><td>关键字</td><td>模糊匹配多个列，实体里没有「关键字」这种字段</td></tr>
 *   <tr><td>全部可选</td><td>查询条件都可空，实体字段有 NOT NULL 约束</td></tr>
 * </table>
 *
 * <h3>为什么必须有时间范围</h3>
 * <p>这张表随时间<b>线性增长且永不删除</b>。不带时间条件的分页查询，
 * 翻到后面几页时 {@code LIMIT offset, size} 要扫描并丢弃 offset 行，
 * 数据量到千万级时单次查询可能要几十秒。</p>
 *
 * <p>因此 {@link #startTime} / {@link #endTime} 允许为空（默认查最近的数据），
 * 但前端界面上应该默认填上「最近 7 天」。</p>
 */
@Data
public class SysOperationLogQuery implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 页码，从 1 开始 */
    @Min(value = 1, message = "页码不能小于 1")
    private Long pageNum = 1L;

    /**
     * 每页条数，上限 100。
     *
     * <p>比业务列表更严格：操作日志单行可能含很长的 {@code request_params}，
     * 一次返回 200 条会让响应体达到几 MB。</p>
     */
    @Min(value = 1, message = "每页条数不能小于 1")
    @Max(value = 100, message = "每页条数不能超过 100")
    private Long pageSize = 10L;

    /**
     * 关键字，同时模糊匹配 {@code operation}（操作描述）和 {@code username}（操作人账号）。
     *
     * <p>只匹配这两列：其他列（如 {@code request_params}）是 text 类型，
     * 模糊查询会全表扫描。</p>
     */
    private String keyword;

    /** 模块筛选，如 {@code exam} */
    private String module;

    /** 操作类型筛选：CREATE / UPDATE / DELETE / GRANT / LOGIN / LOGOUT / EXPORT */
    private String operationType;

    /** 操作人ID筛选 */
    private Long userId;

    /** 执行结果筛选：SUCCESS / FAIL */
    private String result;

    /** 对象类型筛选，如 {@code exam_project} */
    private String targetType;

    /** 对象ID筛选。配合 {@link #targetType} 可查「这条数据被谁改过」 */
    private String targetId;

    /**
     * 链路追踪ID筛选。
     *
     * <p>排查某个请求时，从日志文件拿到 traceId 后，
     * 用它反查「这次请求产生了哪些操作记录」。</p>
     */
    private String traceId;

    /**
     * 开始时间（含），为空表示不限。
     *
     * <p>{@code @DateTimeFormat} 是必须的：query string 里的时间是字符串，
     * Spring 默认只认 ISO 格式（{@code 2026-12-21T21:17:15}）。
     * 不加注解时前端传 {@code 2026-12-21 21:17:15} 会直接 400。</p>
     */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startTime;

    /** 结束时间（含），为空表示不限。格式说明同 {@link #startTime} */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;
}
