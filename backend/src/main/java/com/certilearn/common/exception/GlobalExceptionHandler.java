package com.certilearn.common.exception;

import com.certilearn.common.result.Result;
import com.certilearn.common.result.ResultCode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingPathVariableException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.async.AsyncRequestTimeoutException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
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
 * <h3>为什么只有 9 个 handler</h3>
 * <p>框架内置异常有二十多个，逐个 {@code @ExceptionHandler} 枚举既冗长又会漏。
 * 这里按「<b>异常产生的层次</b>」分组，一个方法覆盖一组类型：</p>
 * <table border="1">
 *   <caption>分组依据</caption>
 *   <tr><th>#</th><th>分组</th><th>覆盖的异常</th><th>响应码</th></tr>
 *   <tr><td>1</td><td>业务规则</td><td>{@link BizException}</td><td>异常自带</td></tr>
 *   <tr><td>2</td><td>参数校验</td><td>@Valid / 方法参数约束 / @Validated</td><td>400 + 字段提示</td></tr>
 *   <tr><td>3</td><td>参数与报文</td><td>缺参、缺 header、缺路径变量、报文解析、类型转换</td><td>400 + 具体参数名</td></tr>
 *   <tr><td>4a</td><td>协议与路由</td><td>405、415、404、413、异步超时</td><td>按异常自报状态码</td></tr>
 *   <tr><td>4b</td><td>无法满足 Accept（406）</td><td>{@link HttpMediaTypeNotAcceptableException}</td><td>406（需直接写响应）</td></tr>
 *   <tr><td>5</td><td>数据完整性</td><td>唯一键冲突、非空/超长/外键</td><td>409 / 400</td></tr>
 *   <tr><td>6</td><td>并发冲突</td><td>乐观锁、悲观锁、取锁失败</td><td>409</td></tr>
 *   <tr><td>7</td><td>数据源不可用</td><td>连接失败、查询超时</td><td>503</td></tr>
 *   <tr><td>8</td><td>兜底</td><td>其余全部（NPE、Bug 等）</td><td>500</td></tr>
 * </table>
 *
 * <p>4a 和 4b 本是同一层，拆开是因为 406 无法用常规方式返回：
 * 客户端 {@code Accept: application/xml} 时 Spring 连 JSON 都写不出去，
 * 必须绕过内容协商直接写响应流，详见 {@link #handleNotAcceptable}。</p>
 *
 * <p><b>为什么不干脆用 {@code @ExceptionHandler(ErrorResponse.class)} 一个搞定</b>：
 * 注解的入参类型是 {@code Class<? extends Throwable>[]}，而 {@link ErrorResponse} 是普通接口
 * （不是 Throwable），编译不过。所以第 4 组只能把具体类型逐个列进同一个方法的 value 数组——
 * 仍然是<b>一个 handler 方法</b>，但类型必须显式写出。新增异常时才需要往数组里补一个类型。</p>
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

    /** 仅用于 406 场景直接写响应体（见 {@link #handleNotAcceptable}） */
    private final ObjectMapper objectMapper;

    public GlobalExceptionHandler(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    // =====================================================================
    // 1. 业务异常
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
    // 2. 参数校验：三种机制，同一个出口
    // =====================================================================

    /**
     * 参数校验失败。
     *
     * <p>本项目里校验失败可能来自三条完全不同的路径，但对外都是"参数有误（400）"，
     * 所以合并成一个 handler，避免维护三份几乎相同的代码：</p>
     * <ul>
     *   <li>{@link MethodArgumentNotValidException}：{@code @Valid @RequestBody}，
     *       message 写在 DTO 字段的注解上</li>
     *   <li>{@link HandlerMethodValidationException}：Spring 6.1+ 的方法参数约束
     *       （如 {@code @RequestParam @Min(1) Integer pageNum}）。Spring Boot 3.2 起官方
     *       建议不要在 Controller 上加 {@code @Validated}，走的就是这条路径</li>
     *   <li>{@link ConstraintViolationException}：类上标了 {@code @Validated} 时的旧 AOP 机制。
     *       留着是为了兼容——只要有人习惯性加上 {@code @Validated}，失败就走这里</li>
     * </ul>
     *
     * <p>多条校验错误时只取第一条并带上字段名，避免前端提示过长。</p>
     */
    @ExceptionHandler({
            MethodArgumentNotValidException.class,
            HandlerMethodValidationException.class,
            ConstraintViolationException.class
    })
    public Result<Void> handleValidation(Exception e, HttpServletRequest request) {
        String message = extractValidationMessage(e);
        log.warn("参数校验失败 uri={} type={} message={}",
                request.getRequestURI(), e.getClass().getSimpleName(), message);
        return Result.fail(ResultCode.BAD_REQUEST, message);
    }

    // =====================================================================
    // 3. 请求参数与报文格式：都是"请求长得不对"，统一 400
    // =====================================================================

    /**
     * 请求参数缺失 / 报文无法解析 / 参数类型不匹配。
     *
     * <p>{@link ServletRequestBindingException} 是父类，一次性覆盖四种"缺东西"的场景：</p>
     * <ul>
     *   <li>{@link MissingServletRequestParameterException}：缺 {@code @RequestParam}</li>
     *   <li>{@link MissingRequestHeaderException}：缺 {@code @RequestHeader}</li>
     *   <li>{@link MissingPathVariableException}：路径模板里没有对应变量</li>
     *   <li>{@code MissingRequestCookieException}：缺 {@code @CookieValue}</li>
     * </ul>
     *
     * <p>注意：这几个异常如果没人处理，会落到最后的兜底 handler 变成 500
     * "服务器繁忙"，用户完全不知道是自己漏传了参数。这正是合并成一组的意义。</p>
     */
    @ExceptionHandler({
            ServletRequestBindingException.class,
            HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class
    })
    public Result<Void> handleBadRequestPayload(Exception e, HttpServletRequest request) {
        String message = extractBadRequestMessage(e);
        log.warn("请求参数有误 uri={} type={} detail={}",
                request.getRequestURI(), e.getClass().getSimpleName(), e.getMessage());
        return Result.fail(ResultCode.BAD_REQUEST, message);
    }

    // =====================================================================
    // 4. 协议与路由：异常自己知道该返回什么状态码
    // =====================================================================

    /**
     * 客户端要求的响应格式无法满足（406）。
     *
     * <p><b>为什么必须单独一个方法</b>：这是唯一一种「普通写法必然失败」的异常。
     * 客户端发 {@code Accept: application/xml} 时，Spring 连 handler 的返回值都写不出去
     * （找不到能产出 XML 的 MessageConverter），会再抛一次同样的异常，
     * 最终前端收到的是<b>空 body 的 406</b>，拿不到任何提示。</p>
     *
     * <p>解法是绕过内容协商，直接用 {@link ObjectMapper} 把 JSON 写进响应流。
     * 这里刻意不返回 {@code Result}，而是自己写，代价是需要手动设置
     * 状态码、Content-Type 和编码。</p>
     */
    @ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
    public void handleNotAcceptable(HttpMediaTypeNotAcceptableException e,
                                    HttpServletRequest request,
                                    HttpServletResponse response) throws java.io.IOException {
        log.warn("不支持的响应格式 uri={} accept={}", request.getRequestURI(),
                request.getHeader("Accept"));
        // 客户端既然只认 XML，就别指望它能读懂业务码，但仍保证响应体是合法 JSON
        response.setStatus(HttpServletResponse.SC_OK);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(
                objectMapper.writeValueAsString(Result.fail(ResultCode.NOT_ACCEPTABLE)));
    }

    /**
     * HTTP 协议层面的错误：方法不支持、媒体类型不匹配、路径不存在、上传过大、异步超时。
     *
     * <p>这一组的特点是<b>异常自己带状态码</b>（都实现了 {@link ErrorResponse}），
     * 所以不需要在代码里硬编码判断，直接读 {@code getStatusCode()} 再映射成
     * {@link ResultCode} 即可。新增框架异常时，只要它实现 ErrorResponse，
     * 把类型加进 value 数组就能复用同一套映射逻辑。</p>
     *
     * <p>关于 404 的两条路径（都保留，因为都可能发生）：</p>
     * <ul>
     *   <li>{@link NoResourceFoundException}：<b>实际最常见的 404</b>。Spring 6.x 默认开启
     *       静态资源映射（{@code spring.web.resources.add-mappings=true}），所以任意不存在的
     *       路径都会先被 ResourceHttpRequestHandler 接住并抛这个异常</li>
     *   <li>{@link NoHandlerFoundException}：只有当静态资源映射被关掉时才会出现。
     *       注意 {@code spring.mvc.throw-exception-if-no-handler-found} 这条配置
     *       自 Spring Boot 3.2 起已废弃（level=error），不要再去配它</li>
     * </ul>
     */
    @ExceptionHandler({
            HttpRequestMethodNotSupportedException.class,
            HttpMediaTypeNotSupportedException.class,
            NoResourceFoundException.class,
            NoHandlerFoundException.class,
            MaxUploadSizeExceededException.class,
            MissingServletRequestPartException.class,
            AsyncRequestTimeoutException.class
    })
    public Result<Void> handleProtocol(Exception e, HttpServletRequest request) {
        int status = e instanceof ErrorResponse er
                ? er.getStatusCode().value()
                : 400;
        String message = extractProtocolMessage(e, status);

        if (status >= 500) {
            log.error("协议层服务端错误 uri={} status={} type={}",
                    request.getRequestURI(), status, e.getClass().getSimpleName(), e);
        } else {
            log.warn("协议层客户端错误 uri={} status={} type={} message={}",
                    request.getRequestURI(), status, e.getClass().getSimpleName(), e.getMessage());
        }
        return Result.fail(mapStatusToCode(status), message);
    }

    // =====================================================================
    // 5. 数据完整性：唯一键冲突是业务语义，不是服务器故障
    // =====================================================================

    /**
     * 数据库完整性约束冲突。
     *
     * <p>内部按子类型分流，因为这两件事对用户的意义完全不同：</p>
     * <ul>
     *   <li>{@link DuplicateKeyException}：唯一键重复，例如 {@code exam_project.uk_code}
     *       插入重复编码。这是用户输入问题 → 409，提示"已存在"</li>
     *   <li>其余（非空约束、字段超长、外键约束）→ 400，提示检查必填项与长度。
     *       如果这类异常频繁出现，说明 Service 层漏了校验，应补 {@code @Valid}</li>
     * </ul>
     *
     * <p>为什么合成一个方法：它们共享同一个父类，且处理方式只差一个分支。
     * Spring 按继承深度匹配，即便只声明父类，子类的真实类型也能在方法内用
     * {@code instanceof} 拿到。</p>
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public Result<Void> handleDataIntegrity(DataIntegrityViolationException e, HttpServletRequest request) {
        String detail = e.getMostSpecificCause().getMessage();
        if (e instanceof DuplicateKeyException) {
            log.warn("唯一键冲突 uri={} detail={}", request.getRequestURI(), detail);
            return Result.fail(ResultCode.CONFLICT, "数据已存在，请勿重复提交");
        }
        log.warn("数据完整性冲突 uri={} detail={}", request.getRequestURI(), detail);
        return Result.fail(ResultCode.BAD_REQUEST, "数据不合法，请检查必填项与长度限制");
    }

    // =====================================================================
    // 6. 并发冲突：乐观锁/悲观锁失败，属于业务冲突而非故障
    // =====================================================================

    /**
     * 并发修改冲突。
     *
     * <p>{@link ConcurrencyFailureException} 一次性覆盖三个子类：</p>
     * <ul>
     *   <li>{@code OptimisticLockingFailureException}：MyBatis-Plus 的 {@code @Version}
     *       乐观锁版本号对不上，说明有人在你之前改了同一条记录</li>
     *   <li>{@code PessimisticLockingFailureException}：悲观锁加锁失败</li>
     *   <li>{@code CannotAcquireLockException}：行锁/表锁获取超时</li>
     * </ul>
     *
     * <p>这类异常如果落到兜底会变成 500"服务器繁忙"，但它的正确处理是让用户
     * <b>刷新重试</b>，所以映射为 409 业务冲突。</p>
     */
    @ExceptionHandler(ConcurrencyFailureException.class)
    public Result<Void> handleConcurrencyConflict(ConcurrencyFailureException e, HttpServletRequest request) {
        log.warn("并发修改冲突 uri={} type={} message={}",
                request.getRequestURI(), e.getClass().getSimpleName(), e.getMessage());
        return Result.fail(ResultCode.CONFLICT, "数据已被他人修改，请刷新后重试");
    }

    // =====================================================================
    // 7. 数据源不可用：可重试的临时故障
    // =====================================================================

    /**
     * 数据库连接失败或查询超时。
     *
     * <p>与"代码 Bug"区分开的意义在于：这类问题通常是瞬时的（DB 重启、连接池耗尽、
     * 慢查询超时），用户重试往往就能成功。日志用 error 级别打全堆栈（需要运维介入），
     * 但对用户只给 503 的模糊提示。</p>
     */
    @ExceptionHandler({
            DataAccessResourceFailureException.class,
            QueryTimeoutException.class
    })
    public Result<Void> handleDataSourceUnavailable(Exception e, HttpServletRequest request) {
        log.error("数据源不可用 uri={} type={}", request.getRequestURI(), e.getClass().getSimpleName(), e);
        return Result.fail(ResultCode.SERVICE_UNAVAILABLE);
    }

    // =====================================================================
    // 8. 兜底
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
    // 9. 授权失败（403）
    // =====================================================================

    /**
     * 已登录但无权限访问该资源。
     *
     * <p><b>为什么必须单独处理</b>：{@code @PreAuthorize} 拒绝时抛
     * {@link AccessDeniedException}，它发生在 Controller 方法调用期间，
     * 属于 {@code DispatcherServlet} 之后，因此会落到本类的兜底 handler
     * {@link #handleException}，被转成 500「服务器繁忙」。</p>
     *
     * <p>症状是：用户明明是无权限，却看到"服务器繁忙"，日志里只有一条
     * 「未捕获异常」，排查时完全看不出是权限问题。</p>
     *
     * <p><b>与 401 的分工</b>：401 表示「不知道你是谁」（过滤器链抛出，
     * 由 {@code SecurityConfig} 的 {@code AuthenticationEntryPoint} 处理）；
     * 403 表示「知道你是谁，但你不能做这件事」（本方法处理）。</p>
     */
    @ExceptionHandler(AccessDeniedException.class)
    public Result<Void> handleAccessDenied(AccessDeniedException e, HttpServletRequest request) {
        log.warn("权限不足 uri={} method={} message={}",
                request.getRequestURI(), request.getMethod(), e.getMessage());
        return Result.fail(ResultCode.FORBIDDEN);
    }

    // =====================================================================
    // 私有工具
    // =====================================================================

    /**
     * 从三种校验异常里提取"第一条错误 + 字段名"。
     */
    private String extractValidationMessage(Exception e) {
        if (e instanceof MethodArgumentNotValidException ex) {
            return ex.getBindingResult().getFieldErrors().stream()
                    .findFirst()
                    .map(this::formatFieldError)
                    .orElse(ResultCode.BAD_REQUEST.getMessage());
        }
        if (e instanceof HandlerMethodValidationException ex) {
            return ex.getAllErrors().stream()
                    .findFirst()
                    .map(MessageSourceResolvable::getDefaultMessage)
                    .orElse(ResultCode.BAD_REQUEST.getMessage());
        }
        if (e instanceof ConstraintViolationException ex) {
            return ex.getConstraintViolations().stream()
                    .findFirst()
                    .map(ConstraintViolation::getMessage)
                    .orElse(ResultCode.BAD_REQUEST.getMessage());
        }
        return ResultCode.BAD_REQUEST.getMessage();
    }

    /**
     * 提取"请求长得不对"的具体原因，尽量带上参数名，方便前端定位。
     */
    private String extractBadRequestMessage(Exception e) {
        if (e instanceof MissingServletRequestParameterException ex) {
            return "缺少参数：" + ex.getParameterName();
        }
        if (e instanceof MissingRequestHeaderException ex) {
            return "缺少请求头：" + ex.getHeaderName();
        }
        if (e instanceof MissingPathVariableException ex) {
            return "缺少路径参数：" + ex.getVariableName();
        }
        if (e instanceof MethodArgumentTypeMismatchException ex) {
            return "参数 " + ex.getName() + " 格式不正确";
        }
        // HttpMessageNotReadableException 的 detail 可能含类名，不直接透出
        return "请求体格式不正确";
    }

    /**
     * 提取协议层错误的具体原因。状态码已由异常给出，这里只负责文案。
     */
    private String extractProtocolMessage(Exception e, int status) {
        if (e instanceof HttpRequestMethodNotSupportedException ex) {
            return "该接口不支持 " + ex.getMethod() + " 请求";
        }
        if (e instanceof HttpMediaTypeNotSupportedException ex) {
            return "不支持的 Content-Type：" + ex.getContentType();
        }
        if (e instanceof NoHandlerFoundException || e instanceof NoResourceFoundException) {
            return "请求的资源不存在";
        }
        if (e instanceof MaxUploadSizeExceededException) {
            return "上传文件超过大小限制";
        }
        if (e instanceof MissingServletRequestPartException ex) {
            return "缺少上传文件：" + ex.getRequestPartName();
        }
        if (e instanceof AsyncRequestTimeoutException) {
            return "请求处理超时，请稍后重试";
        }
        // 未知类型按状态码给通用文案
        return status >= 500
                ? ResultCode.SERVER_ERROR.getMessage()
                : ResultCode.BAD_REQUEST.getMessage();
    }

    /**
     * HTTP 状态码 → 业务状态码。只映射对外暴露过的码值，其余按 4xx/5xx 归并。
     */
    private ResultCode mapStatusToCode(int status) {
        return switch (status) {
            case 400 -> ResultCode.BAD_REQUEST;
            case 401 -> ResultCode.UNAUTHORIZED;
            case 403 -> ResultCode.FORBIDDEN;
            case 404 -> ResultCode.NOT_FOUND;
            case 405 -> ResultCode.METHOD_NOT_ALLOWED;
            case 406 -> ResultCode.NOT_ACCEPTABLE;
            case 409 -> ResultCode.CONFLICT;
            case 413 -> ResultCode.PAYLOAD_TOO_LARGE;
            case 415 -> ResultCode.UNSUPPORTED_MEDIA_TYPE;
            case 503 -> ResultCode.SERVICE_UNAVAILABLE;
            default -> status >= 500 ? ResultCode.SERVER_ERROR : ResultCode.BAD_REQUEST;
        };
    }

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
