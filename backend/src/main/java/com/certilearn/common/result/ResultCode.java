package com.certilearn.common.result;

/**
 * 业务状态码枚举。
 *
 * <p>为什么用枚举而不是常量类或魔法数字：</p>
 * <ul>
 *   <li>状态码与提示信息绑定在一起，不会出现"码对了但提示写错"</li>
 *   <li>编译期检查，写错名字直接报错，而 {@code 400} 写成 {@code 401} 编译器不会管</li>
 *   <li>IDE 能通过 {@code ResultCode.} 自动提示所有可用错误码</li>
 *   <li>需要国际化时，只需把 message 换成 messageKey 去查资源文件</li>
 * </ul>
 *
 * <p>号段规划（与 {@code docs/api/api-design.md} 第 5 节保持一致）：</p>
 * <pre>
 * 200     成功
 * 400     参数校验失败
 * 401     未登录或令牌失效
 * 403     无权限
 * 404     资源不存在
 * 405     请求方法不支持
 * 406     不支持的响应格式
 * 409     业务冲突（如编码重复、重复下单）
 * 413     上传内容过大
 * 415     不支持的请求内容类型
 * 500     服务端异常
 * 503     依赖不可用（数据库连接失败、查询超时）
 * </pre>
 *
 * <p>号段扩展规则：通用错误沿用 HTTP 语义；某个模块需要大量细分错误码时，
 * 由该模块自行申请号段（如 1001xxx 表示 exam 模块），避免所有人都往 400 上堆。</p>
 */
public enum ResultCode {

    /** 成功 */
    SUCCESS(200, "success"),

    /** 参数校验失败，如 @NotBlank 未通过、类型转换失败 */
    BAD_REQUEST(400, "请求参数有误"),

    /** 未登录、token 缺失或已过期 */
    UNAUTHORIZED(401, "未登录或登录已过期"),

    /** 已登录但无权限访问该资源 */
    FORBIDDEN(403, "没有操作权限"),

    /** 资源不存在 */
    NOT_FOUND(404, "请求的资源不存在"),

    /** 请求方法不支持，如用 POST 访问只支持 GET 的接口 */
    METHOD_NOT_ALLOWED(405, "请求方法不支持"),

    /** 无法产出客户端要求的响应格式，如 Accept 只要 application/xml 但接口只给 JSON */
    NOT_ACCEPTABLE(406, "接口不支持要求的响应格式"),

    /** 业务冲突，最常见的是唯一键重复 */
    CONFLICT(409, "数据冲突，请检查后重试"),

    /** 上传文件过大 */
    PAYLOAD_TOO_LARGE(413, "上传内容过大"),

    /** 请求的 Content-Type 不被接口支持，如要 JSON 却传了 text/plain */
    UNSUPPORTED_MEDIA_TYPE(415, "不支持的内容类型"),

    /** 服务端异常，对外不暴露细节 */
    SERVER_ERROR(500, "服务器繁忙，请稍后重试"),

    /** 依赖资源暂不可用（数据库连接失败、查询超时等），通常重试即可 */
    SERVICE_UNAVAILABLE(503, "服务暂时不可用，请稍后重试");

    private final int code;
    private final String message;

    ResultCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }
}
