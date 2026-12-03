package com.certilearn.common.exception;

import com.certilearn.common.result.Result;
import com.certilearn.common.result.ResultCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * 全局异常处理器。
 *
 * <p>统一把各类异常转换成 {@link Result}，保证前端拿到的响应体形状一致。
 * 没有这个类时，Spring 默认返回 {@code {timestamp, status, error, path}}，
 * 前端拦截器判断不到 {@code code} 字段，会把错误对象当成业务数据。</p>
 *
 * <h3>设计约定</h3>
 * <ol>
 *   <li><b>HTTP 状态码统一 200</b>，业务结果由响应体里的 {@code code} 表达。
 *       理由：前端 axios 遇到非 2xx 会走 onRejected 分支，拿不到后端给的 message，
 *       用户只能看到 "Request failed with status code 404" 这种无意义提示。</li>
 *   <li><b>异常匹配按继承深度选取最具体的</b>，与 {@code @ExceptionHandler} 的书写顺序无关。
 *       所以 {@link DuplicateKeyException}（子类）和 {@link DataIntegrityViolationException}
 *       （父类）可以共存，不会冲突。</li>
 *   <li><b>兜底 handler 只记日志、不暴露细节</b>。异常 message 可能包含表名、类名、
 *       文件路径，直接返回给前端属于信息泄露。</li>
 * </ol>
 *
 * <h3>维护提示</h3>
 * <p>新增 handler 时，先想清楚"这个异常是客户端问题还是服务端问题"：</p>
 * <ul>
 *   <li>客户端问题（参数错、资源不存在）→ 400 / 404 / 409，message 可以具体</li>
 *   <li>服务端问题（NPE、SQL 错、连接失败）→ 500，message 必须模糊</li>
 * </ul>
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    // =====================================================================
    // 业务异常
    // =====================================================================

    /**
     * 业务规则不满足。这是唯一会保留自定义 message 的"非技术异常"。
     */
    @ExceptionHandler(BizException.class)
    public Result<Void> handleBizException(BizException e, HttpServletRequest request) {
        log.warn("业务异常 uri={} code={} message={}", request.getRequestURI(), e.getCode(), e.getMessage());
        return Result.fail(e.getCode(), e.getMessage());
    }

    // =====================================================================
    // 参数校验类
    // =====================================================================

    /**
     * {@code @Valid @RequestBody} 校验失败。
     *
     * <p>例如 DTO 上标了 {@code @NotBlank(message = "项目名称不能为空")}，请求传了空字符串。
     * 校验错误可能有多个，这里只取第一个并带上字段名，避免前端提示过长。</p>
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<Void> handleMethodArgumentNotValid(MethodArgumentNotValidException e,
                                                     HttpServletRequest request) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(this::formatFieldError)
                .orElse(ResultCode.BAD_REQUEST.getMessage());
        log.warn("参数校验失败 uri={} message={}", request.getRequestURI(), message);
        return Result.fail(ResultCode.BAD_REQUEST, message);
    }

    /**
     * 方法参数上的校验约束失败（Spring 6.1+ 新机制）。
     *
     * <p>例如 {@code @RequestParam @Min(1) Integer pageNum} 传了 0。
     * Spring Boot 3.2 起官方建议不要在 Controller 上加 {@code @Validated}，
     * 走的就是这条路径，而不是 {@link ConstraintViolationException}。</p>
     */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public Result<Void> handleHandlerMethodValidation(HandlerMethodValidationException e,
                                                      HttpServletRequest request) {
        String message = e.getAllErrors().stream()
                .findFirst()
                .map(error -> error.getDefaultMessage())
                .orElse(ResultCode.BAD_REQUEST.getMessage());
        log.warn("方法参数校验失败 uri={} message={}", request.getRequestURI(), message);
        return Result.fail(ResultCode.BAD_REQUEST, message);
    }

    /**
     * 类上加 {@code @Validated} 时的 AOP 方法校验失败（旧机制）。
     *
     * <p>留着是为了兼容：只要有人习惯性给 Controller 加了 {@code @Validated}，
     * 校验失败就会走这里而不是上一条。两种都处理才不会漏。</p>
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public Result<Void> handleConstraintViolation(ConstraintViolationException e,
                                                   HttpServletRequest request) {
        String message = e.getConstraintViolations().stream()
                .findFirst()
                .map(ConstraintViolation::getMessage)
                .orElse(ResultCode.BAD_REQUEST.getMessage());
        log.warn("参数约束校验失败 uri={} message={}", request.getRequestURI(), message);
        return Result.fail(ResultCode.BAD_REQUEST, message);
    }

    /**
     * 请求体无法解析：不是合法 JSON、字段类型不匹配、body 为空。
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public Result<Void> handleHttpMessageNotReadable(HttpMessageNotReadableException e,
                                                      HttpServletRequest request) {
        log.warn("请求体解析失败 uri={} reason={}", request.getRequestURI(), e.getMessage());
        return Result.fail(ResultCode.BAD_REQUEST, "请求体格式不正确");
    }

    /**
     * 缺少必填的请求参数。
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public Result<Void> handleMissingParameter(MissingServletRequestParameterException e,
                                                HttpServletRequest request) {
        log.warn("缺少请求参数 uri={} param={}", request.getRequestURI(), e.getParameterName());
        return Result.fail(ResultCode.BAD_REQUEST, "缺少参数：" + e.getParameterName());
    }

    /**
     * 参数类型转换失败，例如路径上的 {@code /projects/abc} 但方法签名是 {@code Long id}。
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public Result<Void> handleTypeMismatch(MethodArgumentTypeMismatchException e,
                                           HttpServletRequest request) {
        log.warn("参数类型错误 uri={} param={} value={}",
                request.getRequestURI(), e.getName(), e.getValue());
        return Result.fail(ResultCode.BAD_REQUEST, "参数 " + e.getName() + " 格式不正确");
    }

    // =====================================================================
    // 路由与资源类
    // =====================================================================

    /**
     * 请求方法不支持，例如用 POST 访问只声明了 GET 的接口。
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public Result<Void> handleMethodNotSupported(HttpRequestMethodNotSupportedException e,
                                                  HttpServletRequest request) {
        log.warn("请求方法不支持 uri={} method={}", request.getRequestURI(), e.getMethod());
        return Result.fail(ResultCode.METHOD_NOT_ALLOWED,
                "该接口不支持 " + e.getMethod() + " 请求");
    }

    /**
     * 请求的 Content-Type 不支持，例如接口要 JSON 但传了 text/plain。
     */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public Result<Void> handleMediaTypeNotSupported(HttpMediaTypeNotSupportedException e,
                                                     HttpServletRequest request) {
        log.warn("不支持的内容类型 uri={} contentType={}", request.getRequestURI(), e.getContentType());
        return Result.fail(ResultCode.BAD_REQUEST, "不支持的 Content-Type");
    }

    /**
     * 路径完全匹配不到任何 Handler。
     *
     * <p>需要注意：Spring Boot 默认<b>不会</b>抛这个异常，而是走容器的默认 404 页面。
     * 只有在 {@code application.yml} 里配置了
     * {@code spring.mvc.throw-exception-if-no-handler-found: true} 时才会进到这里。</p>
     */
    @ExceptionHandler(NoHandlerFoundException.class)
    public Result<Void> handleNoHandlerFound(NoHandlerFoundException e, HttpServletRequest request) {
        log.warn("接口不存在 uri={}", request.getRequestURI());
        return Result.fail(ResultCode.NOT_FOUND, "接口不存在");
    }

    /**
     * 静态资源找不到（Spring Boot 3.2+ 引入）。
     *
     * <p>访问一个不存在的路径时，Spring 会先尝试当成静态资源处理，失败后抛这个异常。
     * 实际效果等同于 404，所以这里也按 404 处理。</p>
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public Result<Void> handleNoResourceFound(NoResourceFoundException e, HttpServletRequest request) {
        log.warn("资源不存在 uri={}", request.getRequestURI());
        return Result.fail(ResultCode.NOT_FOUND, "请求的资源不存在");
    }

    // =====================================================================
    // 文件上传
    // =====================================================================

    /**
     * 上传文件超过 {@code spring.servlet.multipart.max-file-size} 限制。
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public Result<Void> handleMaxUploadSize(MaxUploadSizeExceededException e,
                                             HttpServletRequest request) {
        log.warn("上传内容过大 uri={}", request.getRequestURI());
        return Result.fail(ResultCode.PAYLOAD_TOO_LARGE, "上传文件超过大小限制");
    }

    // =====================================================================
    // 数据库类
    // =====================================================================

    /**
     * 唯一索引冲突，例如 {@code exam_project.uk_code} 插入重复编码。
     *
     * <p>这是最容易遇到也最应该单独处理的数据库异常：业务上它对应"编码已存在"，
     * 属于用户输入问题（409），而不是服务端故障。如果被兜底 handler 吃成 500，
     * 用户只会看到"服务器繁忙"，完全不知道该怎么办。</p>
     *
     * <p>注意：这个类必须排在 {@link DataIntegrityViolationException} 之前被匹配到。
     * Spring 按继承深度选最具体的 handler，与本方法的书写位置无关，
     * 所以即便写在父类 handler 后面也能正确命中。</p>
     */
    @ExceptionHandler(DuplicateKeyException.class)
    public Result<Void> handleDuplicateKey(DuplicateKeyException e, HttpServletRequest request) {
        log.warn("唯一键冲突 uri={} message={}", request.getRequestURI(), e.getMostSpecificCause().getMessage());
        return Result.fail(ResultCode.CONFLICT, "数据已存在，请勿重复提交");
    }

    /**
     * 其他数据完整性问题：非空约束、字段超长、外键约束等。
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public Result<Void> handleDataIntegrityViolation(DataIntegrityViolationException e,
                                                      HttpServletRequest request) {
        log.warn("数据完整性冲突 uri={} message={}", request.getRequestURI(), e.getMostSpecificCause().getMessage());
        return Result.fail(ResultCode.BAD_REQUEST, "数据不合法，请检查必填项与长度限制");
    }

    // =====================================================================
    // 兜底
    // =====================================================================

    /**
     * 兜底处理所有未被上面匹配的异常。
     *
     * <p>两个原则：</p>
     * <ol>
     *   <li><b>日志打全</b>：包含 URI 和完整堆栈，否则并发时无法定位是哪个请求出的问题</li>
     *   <li><b>响应模糊</b>：只返回通用文案。异常 message 可能是
     *       "Cannot invoke com.certilearn.exam.entity.ExamProject.getName() because o is null"，
     *       直接返回会把包名、类名、字段名全部泄露</li>
     * </ol>
     *
     * <p>不捕获 {@link Error}（如 OutOfMemoryError）：JVM 已处于不可恢复状态，
     * 即使捕获也无法正常响应，交给进程退出和重启更合理。</p>
     */
    @ExceptionHandler(Exception.class)
    public Result<Void> handleException(Exception e, HttpServletRequest request) {
        log.error("未捕获异常 uri={} method={}", request.getRequestURI(), request.getMethod(), e);
        return Result.fail(ResultCode.SERVER_ERROR);
    }

    // =====================================================================
    // 私有工具
    // =====================================================================

    /**
     * 把字段校验错误格式化成 "字段名: 提示"。
     *
     * <p>只有提示信息时容易让前端困惑是哪个字段错了，带上字段名便于定位。</p>
     */
    private String formatFieldError(FieldError error) {
        String defaultMessage = error.getDefaultMessage();
        if (defaultMessage == null || defaultMessage.isBlank()) {
            return error.getField() + " 校验失败";
        }
        return error.getField() + ": " + defaultMessage;
    }
}
