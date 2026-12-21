package com.certilearn.common.logging;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/**
 * TraceId 过滤器：给每个请求分配一个唯一标识，写入 MDC，让该请求产生的所有日志都能被串起来。
 *
 * <h3>解决什么问题</h3>
 * <p>一个请求会打出十几行日志，多个用户并发时这些行在文件里交错在一起。
 * 没有标识就无法判断哪几行属于同一次请求。</p>
 *
 * <h3>MDC 是什么</h3>
 * <p>MDC（Mapped Diagnostic Context）是 SLF4J 提供的、<b>绑定在当前线程上的一个 Map</b>。
 * 往里面放一次键值，这一线程后续每一行日志都会被 Logback 自动拼上这个值，
 * 业务代码不需要在每行 {@code log.info} 里手动传。</p>
 *
 * <p>一次 HTTP 请求在 Tomcat 里由一个线程从头跑到尾，所以「进来时放一次」就能覆盖全程。</p>
 *
 * <h3>为什么必须排在 Spring Security 之前</h3>
 * <p>认证失败恰恰是最需要排查的场景。如果本过滤器排在安全链之后，
 * 认证阶段的日志就没有 traceId。{@link Order} 设为
 * {@link Ordered#HIGHEST_PRECEDENCE}，而 Spring Security 的过滤器链顺序是 -100，
 * 因此本过滤器一定先执行。</p>
 *
 * <h3>已知限制（后续步骤处理）</h3>
 * <p>MDC 是线程私有的。请求交给 {@code @Async} 线程池或 MQ 消费者后，
 * 新线程的 MDC 是空的，traceId 会断。到做异步/MQ 那一步时，
 * 用 {@code TaskDecorator} 或消息头传递解决。</p>
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TraceIdFilter extends OncePerRequestFilter {

    /** MDC 中 traceId 的键名。必须与 logback-spring.xml 里的 %X{traceId} 一致 */
    public static final String TRACE_ID = "traceId";

    /** MDC 中 userId 的键名。由 JwtAuthenticationFilter 在认证成功后写入 */
    public static final String USER_ID = "userId";

    /** 请求头名称。网关或多服务调用时，上游已生成 id，必须沿用才能串成一条链 */
    public static final String HEADER = "X-Trace-Id";

    /** traceId 长度上限。防止恶意超长请求头把日志文件撑爆 */
    private static final int MAX_LENGTH = 64;

    private static final Logger log = LoggerFactory.getLogger(TraceIdFilter.class);

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String traceId = resolveTraceId(request);

        // ① 放进 MDC。从这一行之后，本线程的所有日志自动带上 traceId
        MDC.put(TRACE_ID, traceId);

        // ② 回写响应头。前端报错时可以把 id 贴给后端，后端直接 grep 拿到完整链路
        response.setHeader(HEADER, traceId);

        long start = System.currentTimeMillis();

        // ③ 入口日志：方法 + URI + IP。
        //    IP 只在这里打一条，不放进 MDC —— 每行都打会占满版面，有 traceId 就能反查这一条
        if (log.isInfoEnabled()) {
            log.info("--> {} {} ip={}", request.getMethod(), request.getRequestURI(), clientIp(request));
        }

        try {
            filterChain.doFilter(request, response);
        } finally {
            // ④ 出口日志：状态码 + 耗时。
            //    放在 finally 保证抛异常时也记录，否则「请求失败」这件事本身会没日志
            long cost = System.currentTimeMillis() - start;
            log.info("<-- {} {} status={} cost={}ms",
                    request.getMethod(), request.getRequestURI(), response.getStatus(), cost);

            // ⑤ 必须清理。Tomcat 线程会复用，不清会把上一个请求的 traceId
            //    和 userId 带到下一个请求，日志就串号了
            MDC.remove(TRACE_ID);
            MDC.remove(USER_ID);
        }
    }

    /**
     * 决定本次请求用哪个 traceId。
     *
     * <p>优先沿用请求头里的值：多服务调用时上游已经生成，沿用才能把两个服务的日志串成一条。
     * 没有或格式不合法时才自己生成。</p>
     *
     * <p><b>为什么要校验格式</b>：请求头由客户端控制，不校验等于允许外部往日志里注入任意内容
     * （比如塞入换行符伪造日志行，或塞入超长字符串撑爆磁盘）。</p>
     *
     * @return 合法的 traceId，保证非空
     */
    private String resolveTraceId(HttpServletRequest request) {
        String fromHeader = request.getHeader(HEADER);
        if (isValid(fromHeader)) {
            return fromHeader;
        }
        // UUID 去掉横线，得到 32 位十六进制串
        return UUID.randomUUID().toString().replace("-", "");
    }

    /**
     * 只接受「字母、数字、横线、下划线」组成的字符串，且长度不超过 {@link #MAX_LENGTH}。
     * 这个白名单足以覆盖常见的链路追踪 id（如 W3C 的 32 位十六进制），同时挡掉注入风险。
     */
    private boolean isValid(String value) {
        if (value == null || value.isEmpty() || value.length() > MAX_LENGTH) {
            return false;
        }
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            boolean ok = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
                    || (c >= '0' && c <= '9') || c == '-' || c == '_';
            if (!ok) {
                return false;
            }
        }
        return true;
    }

    /**
     * 取客户端真实 IP。
     *
     * <p>请求经过 Nginx 等代理后，{@code getRemoteAddr()} 拿到的是代理的 IP，
     * 真实地址在 {@code X-Forwarded-For} 里。该头格式为
     * {@code 客户端IP, 代理1IP, 代理2IP}，第一个才是客户端。</p>
     *
     * <p><b>注意</b>：这个头可以被客户端伪造，只适合排查问题，不能用于安全判断。</p>
     */
    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isEmpty()) {
            int comma = forwarded.indexOf(',');
            return comma > 0 ? forwarded.substring(0, comma).trim() : forwarded.trim();
        }
        return request.getRemoteAddr();
    }
}
