package com.certilearn.common.result;

import com.fasterxml.jackson.annotation.JsonIgnore;

/**
 * 统一响应体，对应前端 {@code ApiResult} 接口。
 *
 * <p>结构：</p>
 * <pre>
 * {
 *   "code": 200,
 *   "message": "success",
 *   "data": {}
 * }
 * </pre>
 *
 * <p>设计要点：</p>
 * <ol>
 *   <li><b>字段全部 final，无 setter</b>：响应对象创建后不可变，避免在 Controller / Advice
 *       里被意外改写。Jackson 通过 getter 读取字段，不影响序列化。</li>
 *   <li><b>构造器私有，只暴露静态工厂方法</b>：调用方无法构造出"半成品"对象，也强制了
 *       "成功用 ok、失败用 fail"的语义表达。</li>
 *   <li><b>code 使用 200 表示成功</b>：与 HTTP 状态码保持一致，避免在 0 和 200 之间来回换算。
 *       与前端拦截器的约定见 {@code frontend/src/api/request.ts}。</li>
 * </ol>
 *
 * @param <T> 业务数据类型
 */
public class Result<T> implements java.io.Serializable {

    private static final long serialVersionUID = 1L;

    /** 业务状态码，200 表示成功，其余见 {@link ResultCode} */
    private final int code;

    /** 提示信息，失败时用于前端展示 */
    private final String message;

    /** 业务数据，失败时通常为 null */
    private final T data;

    private Result(int code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
    }

    // ---------------------------------------------------------------------
    // 成功
    // ---------------------------------------------------------------------

    /**
     * 成功且无返回数据。适用于"删除成功""操作成功"这类不需要回传内容的场景。
     */
    public static Result<Void> ok() {
        return new Result<>(ResultCode.SUCCESS.getCode(), ResultCode.SUCCESS.getMessage(), null);
    }

    /**
     * 成功并返回数据。
     */
    public static <T> Result<T> ok(T data) {
        return new Result<>(ResultCode.SUCCESS.getCode(), ResultCode.SUCCESS.getMessage(), data);
    }

    /**
     * 成功并返回数据，同时自定义提示信息。
     */
    public static <T> Result<T> ok(String message, T data) {
        return new Result<>(ResultCode.SUCCESS.getCode(), message, data);
    }

    // ---------------------------------------------------------------------
    // 失败
    // ---------------------------------------------------------------------

    /**
     * 失败，按 {@link ResultCode} 取默认提示。
     * <p>注意：{@code Result<Void>} 与 {@code Result<ExamProjectAdminVO>} 不是同一个泛型类型，
     * 但方法返回的泛型由调用处推导，所以此处用 {@code <T>} 而非写死 Void。</p>
     */
    public static <T> Result<T> fail(ResultCode resultCode) {
        return new Result<>(resultCode.getCode(), resultCode.getMessage(), null);
    }

    /**
     * 失败，使用 {@link ResultCode} 的状态码，但自定义提示信息。
     * <p>最常用：{@code return Result.fail(ResultCode.NOT_FOUND, "考试项目不存在");}</p>
     */
    public static <T> Result<T> fail(ResultCode resultCode, String message) {
        return new Result<>(resultCode.getCode(), message, null);
    }

    /**
     * 失败，完全自定义状态码与提示。
     * <p>仅在 {@link ResultCode} 无法覆盖时使用，优先走枚举以保证错误码集中管理。</p>
     */
    public static <T> Result<T> fail(int code, String message) {
        return new Result<>(code, message, null);
    }

    // ---------------------------------------------------------------------
    // 读取
    // ---------------------------------------------------------------------

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }

    public T getData() {
        return data;
    }

    /**
     * 是否成功。供调用方判断，避免到处写 {@code code == 200}。
     *
     * <p>标 {@link JsonIgnore} 的原因：Jackson 会把 {@code isXxx()} 形式的 getter
     * 也当成属性序列化，导致响应体多出一个 {@code success} 字段。而前后端约定的响应结构
     * 只有 {@code code} / {@code message} / {@code data} 三个字段，多出来的字段会让契约
     * 与文档不一致。这只是给 Java 调用方用的便利方法，不属于协议的一部分。</p>
     */
    @JsonIgnore
    public boolean isSuccess() {
        return this.code == ResultCode.SUCCESS.getCode();
    }
}
