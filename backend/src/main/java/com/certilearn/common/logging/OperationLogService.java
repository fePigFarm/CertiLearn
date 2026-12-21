package com.certilearn.common.logging;

/**
 * 操作日志写入接口。
 *
 * <h3>为什么切面不直接调用 Mapper</h3>
 * <p>{@link OperationLogAspect} 在 {@code common} 包，{@code SysOperationLogMapper}
 * 在 {@code system} 包。让 common 依赖 system 会造成<b>包依赖倒置</b>：
 * common 是最底层的公共包，不该知道任何业务模块的存在。</p>
 *
 * <p>用接口隔开后：切面只知道「有地方能存日志」，不关心存到哪。
 * 将来换成写 MQ、写文件，切面一行都不用改。</p>
 *
 * <h3>为什么接口在 common，实现在 system</h3>
 * <p>接口是调用契约，属于公共层；实现依赖具体表结构，属于业务层。
 * 这样 common 只依赖自己的接口，依赖方向始终是「业务 → 公共」，不会反过来。</p>
 */
public interface OperationLogService {

    /**
     * 异步保存一条操作日志。
     *
     * <p><b>调用方立即返回，不等待写库完成。</b>方法内部捕获所有异常，
     * 不会向调用方抛出——审计日志写失败不能影响已经成功的业务操作。</p>
     *
     * @param record 待写入的记录，字段已采集完成
     */
    void saveAsync(OperationLogRecord record);

    /**
     * 操作日志的传输对象。
     *
     * <h3>为什么用单独的 Record 而不是直接用实体</h3>
     * <p>实体 {@code SysOperationLog} 在 {@code system} 包，切面不能引用它。
     * 用一个纯数据的 Record 承载采集结果，跨层传递时不暴露表结构。</p>
     *
     * <p>用 {@code record} 而不是普通类：它是不可变的数据载体，
     * 创建后字段不会被改，适合在跨线程传递的场景使用。</p>
     *
     * @param traceId       链路ID
     * @param userId        操作人ID，系统操作为 null
     * @param module        模块名
     * @param operation     操作描述
     * @param operationType 操作类型
     * @param targetType    对象表名
     * @param httpMethod    HTTP 方法
     * @param requestUri    请求路径
     * @param requestParams 已脱敏的参数
     * @param result        执行结果
     * @param errorMsg      失败原因
     * @param ip            客户端 IP
     * @param userAgent     UA
     * @param costMs        耗时
     */
    record OperationLogRecord(
            String traceId,
            Long userId,
            String module,
            String operation,
            String operationType,
            String targetType,
            String httpMethod,
            String requestUri,
            String requestParams,
            String result,
            String errorMsg,
            String ip,
            String userAgent,
            Integer costMs
    ) {
    }
}
