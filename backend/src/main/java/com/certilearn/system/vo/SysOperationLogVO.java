package com.certilearn.system.vo;

import com.certilearn.common.jackson.JsonLongToString;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 操作日志列表与详情的响应数据。
 *
 * <h3>为什么不能直接返回实体 {@code SysOperationLog}</h3>
 * <table border="1">
 *   <tr><th>问题</th><th>说明</th></tr>
 *   <tr><td>雪花ID精度</td><td>{@code id} 是 19 位 Long，JS 解析会丢精度，
 *       必须转成字符串（用 {@code @JsonLongToString}）</td></tr>
 *   <tr><td>字段冗余</td><td>实体有 18 个字段，列表页只需要 10 个。
 *       全返回会让响应体大一倍以上</td></tr>
 *   <tr><td>耦合</td><td>表结构一改，前端就跟着坏</td></tr>
 * </table>
 *
 * <h3>为什么 {@code traceId} 要返回给前端</h3>
 * <p>用户反馈「刚才操作失败了」，前端可以把这条日志的 traceId 一起提交，
 * 后端直接 {@code grep} 日志文件拿到完整执行过程，不用靠时间猜。</p>
 */
@Data
public class SysOperationLogVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 操作日志ID */
    @JsonLongToString
    private Long id;

    /** 链路追踪ID，可用于查日志文件 */
    private String traceId;

    /** 操作人ID */
    @JsonLongToString
    private Long userId;

    /**
     * 操作人账号快照。
     *
     * <p>即使该用户后来被删除，这里仍然显示当时的账号——
     * 这正是快照存在的意义。</p>
     */
    private String username;

    /** 所属模块 */
    private String module;

    /** 操作描述 */
    private String operation;

    /** 操作类型 */
    private String operationType;

    /** 对象类型 */
    private String targetType;

    /** 对象ID */
    private String targetId;

    /** HTTP 方法 */
    private String httpMethod;

    /** 请求路径 */
    private String requestUri;

    /** 执行结果：SUCCESS / FAIL */
    private String result;

    /** 失败原因 */
    private String errorMsg;

    /** 客户端IP */
    private String ip;

    /** 耗时，单位毫秒 */
    private Integer costMs;

    /** 操作时间 */
    private LocalDateTime createdAt;

    // ==================== 以下字段只在详情接口返回 ====================

    /**
     * 请求参数快照（已脱敏）。
     *
     * <p><b>只在详情接口返回，列表接口置为 null</b>：
     * 这个字段可能有 2000 字符，列表页 10 条就是 20KB，纯属浪费带宽。
     * 用户点开某一条再看参数，是更合理的交互。</p>
     */
    private String requestParams;

    /** 浏览器 UA，只在详情接口返回 */
    private String userAgent;
}
