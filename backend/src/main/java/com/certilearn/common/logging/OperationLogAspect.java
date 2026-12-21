package com.certilearn.common.logging;

import com.certilearn.common.audit.CurrentUserHolder;
import jakarta.servlet.http.HttpServletRequest;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * 操作日志切面。拦截标注了 {@link OperationLog} 的方法，采集操作信息。
 *
 * <h3>为什么用 AOP，而不是在方法里写采集代码</h3>
 * <pre>
 * 不用 AOP：每个方法里加 10 行采集代码
 *           → 业务逻辑和审计逻辑混在一起，改一个字段要改几十个方法
 *
 * 用 AOP：  方法上贴 @OperationLog("新增考试项目")
 *           → 业务方法只表达业务
 *           → 采集逻辑集中在这里，改一处全生效
 * </pre>
 *
 * <h3>为什么用 {@code @Around} 而不是 {@code @Before} / {@code @After}</h3>
 * <table border="1">
 *   <tr><th>注解</th><th>能拿到</th><th>问题</th></tr>
 *   <tr><td>{@code @Before}</td><td>参数</td><td>不知道成功还是失败</td></tr>
 *   <tr><td>{@code @AfterReturning}</td><td>返回值</td><td>抛异常时不执行，失败的操作就丢了</td></tr>
 *   <tr><td>{@code @AfterThrowing}</td><td>异常</td><td>成功时不执行，要写两个方法还要合并</td></tr>
 *   <tr><td><b>{@code @Around}</b></td><td>全部</td><td>需要自己调 {@code proceed()}，但一个方法覆盖所有情况</td></tr>
 * </table>
 *
 * <p><b>失败的操作恰恰最需要审计</b>，所以必须能同时覆盖成功和失败。</p>
 *
 * <h3>当前阶段：只打印，不写库</h3>
 * <p>本步只把采集结果打到控制台，验证「抓得对」。落库在下一步接入。</p>
 */
@Aspect
@Component
public class OperationLogAspect {

    private static final Logger log = LoggerFactory.getLogger(OperationLogAspect.class);

    private final ParamMasker paramMasker;
    private final OperationLogService operationLogService;

    public OperationLogAspect(ParamMasker paramMasker, OperationLogService operationLogService) {
        this.paramMasker = paramMasker;
        this.operationLogService = operationLogService;
    }

    /**
     * 拦截所有标注了 {@link OperationLog} 的方法。
     *
     * <p>切点表达式含义：任意返回值、任意类、任意方法，只要方法上有该注解。</p>
     */
    @Around("@annotation(operationLog)")
    public Object around(ProceedingJoinPoint joinPoint, OperationLog operationLog) throws Throwable {
        long start = System.currentTimeMillis();

        // 参数在方法执行前采集。执行后对象可能被修改，那时记录的就不是「入参」了
        String params = operationLog.saveParams()
                ? paramMasker.toMaskedJson(joinPoint.getArgs())
                : null;

        String result = "SUCCESS";
        String errorMsg = null;

        try {
            // 执行真正的业务方法。不调这一行，业务就不会执行
            return joinPoint.proceed();
        } catch (Throwable e) {
            // 业务抛异常 = 操作失败。记录原因后必须重新抛出，
            // 否则异常被吞掉，前端会收到「成功」，事务也可能不按预期回滚
            result = "FAIL";
            errorMsg = e.getMessage();
            throw e;
        } finally {
            // 放在 finally：无论成功、失败还是抛异常，都要记录
            long cost = System.currentTimeMillis() - start;
            dispatch(joinPoint, operationLog, params, result, errorMsg, cost);
        }
    }

    /**
     * 取客户端真实 IP。
     *
     * <p>经过 Nginx 等代理后 {@code getRemoteAddr()} 拿到的是代理 IP，
     * 真实地址在 {@code X-Forwarded-For} 里，格式为 {@code 客户端IP, 代理1IP, ...}，
     * 第一个才是客户端。</p>
     *
     * <p><b>注意</b>：该头可被伪造，只用于排查，不能作为安全判断依据。</p>
     */
    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isEmpty()) {
            int comma = forwarded.indexOf(',');
            return comma > 0 ? forwarded.substring(0, comma).trim() : forwarded.trim();
        }
        return request.getRemoteAddr();
    }

    /**
     * 组装并派发一条操作日志。
     *
     * <p>采集在请求线程完成（要拿 MDC、请求上下文），写入数据库交给
     * {@link OperationLogService#saveAsync} 在异步线程执行。</p>
     */
    private void dispatch(ProceedingJoinPoint joinPoint,
                          OperationLog annotation,
                          String params,
                          String result,
                          String errorMsg,
                          long cost) {
        // traceId 和 userId 都从 MDC 取：过滤器已放入，不用重复计算
        String traceId = MDC.get(TraceIdFilter.TRACE_ID);
        String userIdStr = MDC.get(TraceIdFilter.USER_ID);

        // 兜底：万一 MDC 没取到（比如定时任务里调用），从 SecurityContext 补一次
        Long userId = null;
        if (userIdStr != null && !userIdStr.isEmpty()) {
            userId = Long.valueOf(userIdStr);
        } else {
            userId = CurrentUserHolder.getUserId();
        }

        // 请求信息。定时任务等非 HTTP 场景取不到，全部为 null
        HttpServletRequest request = currentRequest();

        OperationLogService.OperationLogRecord record = new OperationLogService.OperationLogRecord(
                traceId,
                userId,
                annotation.module(),
                annotation.operation(),
                annotation.type().name(),
                annotation.targetType(),
                request == null ? null : request.getMethod(),
                request == null ? null : request.getRequestURI(),
                params,
                result,
                errorMsg,
                request == null ? null : clientIp(request),
                request == null ? null : request.getHeader("User-Agent"),
                (int) cost);

        // 交给异步线程写库。本行立即返回，不等数据库
        operationLogService.saveAsync(record);
    }

    /**
     * 取当前请求。
     *
     * <p>{@code RequestContextHolder} 底层是 ThreadLocal，由 Spring MVC 在请求进入时设置。
     * 定时任务、MQ 消费者里没有 HTTP 请求，会返回 {@code null}。</p>
     */
    private HttpServletRequest currentRequest() {
        var attrs = RequestContextHolder.getRequestAttributes();
        if (attrs instanceof ServletRequestAttributes servletAttrs) {
            return servletAttrs.getRequest();
        }
        return null;
    }
}
