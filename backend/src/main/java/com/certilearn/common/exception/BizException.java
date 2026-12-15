package com.certilearn.common.exception;

import com.certilearn.common.result.ResultCode;

/**
 * 业务异常。
 *
 * <p>用于"业务规则不满足"这类可预期的失败，例如：编码重复、资源不存在、状态不允许操作。
 * 这类异常<b>不是程序 bug</b>，而是要告诉前端"你的请求在业务上不成立"，所以会被
 * {@link GlobalExceptionHandler} 转成正常的 200 响应 + 业务错误码。</p>
 *
 * <p>与之相对，{@code NullPointerException}、{@code SQLException} 这类是不可预期的缺陷，
 * 应当走兜底 handler 返回 500，并且不把细节暴露给前端。</p>
 *
 * <p>为什么继承 {@link RuntimeException} 而不是 {@link Exception}：</p>
 * <ul>
 *   <li>受检异常会污染整条调用链的签名，Service 接口方法都要 {@code throws xxx}</li>
 *   <li>业务异常通常无法在中间层"就地恢复"，只能一路上抛到 Controller 层统一处理</li>
 *   <li>Spring 的事务默认只对 {@code RuntimeException} 回滚。虽然本项目后续会用
 *       {@code @Transactional(rollbackFor = Exception.class)} 显式指定，但遵循框架默认值
 *       能减少意外</li>
 * </ul>
 *
 * <p>使用示例：</p>
 * <pre>
 * if (vo == null) {
 *     throw new BizException(ResultCode.NOT_FOUND, "考试项目不存在");
 * }
 * </pre>
 */
public class BizException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /** 业务错误码，对应 {@link ResultCode#getCode()} */
    private final int code;

    /**
     * 用 {@link ResultCode} 构造，提示信息取枚举默认值。
     */
    public BizException(ResultCode resultCode) {
        super(resultCode.getMessage());
        this.code = resultCode.getCode();
    }

    /**
     * 用 {@link ResultCode} 的状态码 + 自定义提示信息构造。最常用。
     *
     * @param resultCode 决定状态码
     * @param message    给用户看的提示，应具体说明"为什么失败"
     */
    public BizException(ResultCode resultCode, String message) {
        super(message);
        this.code = resultCode.getCode();
    }

    /**
     * 完全自定义状态码，仅在 {@link ResultCode} 无法覆盖时使用。
     */
    public BizException(int code, String message) {
        super(message);
        this.code = code;
    }

    /**
     * 需要保留原始异常（如下层抛出的技术异常需要转成业务语义）时使用。
     * 传入 {@code cause} 后，日志里能看到完整调用链，排查不受影响。
     */
    public BizException(ResultCode resultCode, String message, Throwable cause) {
        super(message, cause);
        this.code = resultCode.getCode();
    }

    public int getCode() {
        return code;
    }

    /**
     * 屏蔽父类的堆栈填充，减少高频业务异常的构造开销。
     *
     * <p>业务异常是"正常流程的一部分"，每秒可能抛出很多次，而堆栈信息只在
     * 需要 debug 时才有价值。{@code fillInStackTrace} 是 JVM 里开销较大的操作
     * （要遍历调用栈），关掉它能让异常构造快一个数量级。</p>
     *
     * <p>代价：这个异常的堆栈信息只剩第一行，看不到调用路径。所以如果某个业务异常
     * 需要排查调用来源，就不要用这个类，或者临时改用带 {@code cause} 的构造器。</p>
     */
    @Override
    public synchronized Throwable fillInStackTrace() {
        return this;
    }
}
