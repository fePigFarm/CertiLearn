package com.certilearn.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 操作日志，对应表 {@code sys_operation_log}。
 *
 * <h3>与运行日志的区别</h3>
 * <p>运行日志（{@code logs/*.log}）记录<b>技术过程</b>：SQL、异常栈、耗时，一次请求产生十几行。
 * 本实体记录<b>业务事实</b>：谁、何时、对什么做了什么，一次操作只产生一行。</p>
 *
 * <h3>这是一张 append-only 表</h3>
 * <p>只有「插入」和「查询」，<b>没有更新和删除</b>。因此本实体比业务实体少三个东西：</p>
 * <table border="1">
 *   <tr><th>缺少的</th><th>为什么</th></tr>
 *   <tr><td>{@code updatedAt} / {@code updatedBy}</td><td>写入后不再修改，没有「更新」语义</td></tr>
 *   <tr><td>{@code deleted} + {@code @TableLogic}</td><td>审计记录可修改就失去了证据价值</td></tr>
 * </table>
 *
 * <p><b>注意</b>：不要因为「其他实体都有」就给本类加上 {@code @TableLogic} 或
 * {@code @TableField(fill = ...)}。表里没有对应的列，MyBatis-Plus 生成 SQL 时会报错。</p>
 *
 * <h3>{@code createdAt} 为什么不用自动填充</h3>
 * <p>建表时已写 {@code DEFAULT CURRENT_TIMESTAMP(3)}，插入时不传该字段，由 MySQL 填。
 * 数据库能保证的事，不必让应用层再保证一次——多一层逻辑就多一个失败点。</p>
 */
@Data
@TableName("sys_operation_log")
public class SysOperationLog implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 操作日志ID */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 链路追踪ID，对应 {@code logs/*.log} 中的 traceId。
     *
     * <p>这是本表最有价值的字段之一：拿着它去日志文件 grep，
     * 能看到本次操作的完整执行过程（SQL、耗时、异常栈）。</p>
     *
     * <p>值来自 {@code MDC.get("traceId")}，由 {@code TraceIdFilter} 在请求入口写入。</p>
     */
    private String traceId;

    /**
     * 操作人ID，指向 {@code sys_user.id}。
     *
     * <p>系统自动执行的操作（定时任务、MQ 消费者）为空——
     * 这些场景没有 HTTP 请求，也就没有登录用户。</p>
     */
    private Long userId;

    /**
     * 操作人账号快照。
     *
     * <p><b>为什么有 userId 还要存账号</b>：用户会改名、会被删除。
     * 三年后这条日志若只存 ID，而该账号已不存在，就查不出「当时是谁」。</p>
     *
     * <p>审计记录保存的是「当时发生了什么」，不是「现在能查到什么」。</p>
     */
    private String username;

    /** 所属模块，如 {@code exam} / {@code system} / {@code order} */
    private String module;

    /** 操作描述，如「新增考试项目」「给角色授权」 */
    private String operation;

    /** 操作类型：CREATE/UPDATE/DELETE/GRANT/LOGIN/LOGOUT/EXPORT */
    private String operationType;

    /** 对象类型，如 {@code exam_project}。与 {@link #targetId} 配合可反查某条数据的全部操作历史 */
    private String targetType;

    /**
     * 对象ID。
     *
     * <p><b>为什么是 String 而不是 Long</b>：雪花ID是 19 位，超过 JS 的
     * {@code Number.MAX_SAFE_INTEGER}（16 位），前端直接解析会精度丢失。
     * 存成字符串后前后端都按字符串处理，从源头规避。</p>
     */
    private String targetId;

    /** HTTP方法：GET/POST/PUT/DELETE。系统自动操作时为空 */
    private String httpMethod;

    /** 请求路径 */
    private String requestUri;

    /**
     * 请求参数快照，<b>已脱敏</b>。
     *
     * <p>密码、token、验证码等敏感字段必须在写入前替换为掩码。
     * 脱敏发生在写入前而非查询时：明文一旦落库，备份、从库、运维导出全都有副本，事后擦不干净。</p>
     */
    private String requestParams;

    /** 执行结果：SUCCESS-成功，FAIL-失败 */
    private String result;

    /** 失败原因，仅 {@code result = FAIL} 时有值 */
    private String errorMsg;

    /** 客户端IP */
    private String ip;

    /** 浏览器 UA，用于区分操作端 */
    private String userAgent;

    /** 方法执行耗时，单位：毫秒 */
    private Integer costMs;

    /** 操作时间，由数据库默认值填充 */
    private LocalDateTime createdAt;
}
