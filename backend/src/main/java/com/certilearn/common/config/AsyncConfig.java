package com.certilearn.common.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskDecorator;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * 异步执行配置。
 *
 * <h3>为什么需要 {@code @EnableAsync}</h3>
 * <p>没有这个注解，{@code @Async} 只是个普通注解，方法照样同步执行，
 * 而且<b>不报错、不提示</b>。这是最容易误判的一类配置失误——
 * 你以为丢到后台了，实际上请求线程还在等。</p>
 *
 * <h3>为什么用自定义线程池，不用 Spring 默认的</h3>
 * <table border="1">
 *   <tr><th></th><th>Spring 默认</th><th>自定义</th></tr>
 *   <tr><td>线程数</td><td>核心 8 / 最大 Integer.MAX_VALUE</td><td>核心 2 / 最大 4</td></tr>
 *   <tr><td>队列</td><td>无界（Integer.MAX_VALUE）</td><td>500</td></tr>
 *   <tr><td>线程名</td><td>{@code task-1}（看不出是谁）</td><td>{@code op-log-1}</td></tr>
 *   <tr><td>MDC</td><td>丢失</td><td>通过 TaskDecorator 传递</td></tr>
 * </table>
 *
 * <p><b>无界队列的危险</b>：任务堆积时不会拒绝，只会一直占内存，直到 OOM。
 * 而且这种故障是缓慢累积的，等到发现时已经来不及。</p>
 *
 * <h3>为什么拒绝策略是 CallerRunsPolicy</h3>
 * <p>队列满了说明系统已经过载。此时有三种选择：</p>
 * <ul>
 *   <li>{@code AbortPolicy}（默认）：抛异常，<b>日志直接丢失</b></li>
 *   <li>{@code DiscardPolicy}：静默丢弃，<b>连异常都没有</b></li>
 *   <li><b>{@code CallerRunsPolicy}</b>：退回调用线程（Tomcat 请求线程）执行</li>
 * </ul>
 *
 * <p>选第三个的理由：<b>审计日志丢一条就是一次合规缺口，宁可让用户多等几毫秒。</b>
 * 代价是过载时接口响应变慢——这是刻意的反压，而不是故障。</p>
 */
@Configuration
@EnableAsync
public class AsyncConfig {

    private static final Logger log = LoggerFactory.getLogger(AsyncConfig.class);

    /** 线程名前缀。排查问题时，日志里看到 {@code op-log-2} 就知道是异步写日志的线程 */
    public static final String OPERATION_LOG_EXECUTOR = "operationLogExecutor";

    /**
     * 操作日志专用线程池。
     *
     * <p>为什么不和业务共用默认线程池：审计写库和业务任务的性质完全不同。
     * 混在一起时，一个慢业务任务会把日志任务堵在后面，导致日志延迟很久才落库。</p>
     *
     * <p>线程数只有 2~4：写一条日志是毫秒级的数据库插入，不需要更多。
     * 线程开多了反而增加数据库连接竞争。</p>
     */
    @Bean(name = OPERATION_LOG_EXECUTOR)
    public ThreadPoolTaskExecutor operationLogExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(500);
        executor.setThreadNamePrefix("op-log-");
        executor.setTaskDecorator(new MdcTaskDecorator());
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());

        // 停机时等队列里的日志写完再退出。
        // 不设置的话，应用停止时内存队列里的审计记录直接丢失，
        // 而这些记录对应的业务操作已经成功了——数据不一致
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(10);

        executor.initialize();
        return executor;
    }

    /**
     * MDC 传递装饰器。
     *
     * <h3>为什么必须有这个类</h3>
     * <p>MDC 底层是 {@code ThreadLocal}，<b>线程私有</b>。
     * 任务从请求线程交给线程池后，新线程的 MDC 是空的，
     * 日志里 traceId 和 userId 全部丢失，链路就断了。</p>
     *
     * <pre>
     * 请求线程              op-log-1 线程
     * MDC: traceId=abc  →   MDC: (空)
     * 日志有 id             日志没有 id
     * </pre>
     *
     * <h3>工作方式</h3>
     * <p>{@link TaskDecorator} 在任务<b>提交时</b>被调用，此时还在原线程里，
     * 所以能抓到原线程的 MDC。返回的 Runnable 在<b>新线程里</b>执行，
     * 先把抓到的 MDC 装回去，执行完再清掉（防止污染复用该线程的下一个任务）。</p>
     */
    static class MdcTaskDecorator implements TaskDecorator {

        @Override
        public Runnable decorate(Runnable runnable) {
            // 提交时：当前还是请求线程，能取到完整的 MDC
            Map<String, String> context = MDC.getCopyOfContextMap();

            return () -> {
                Map<String, String> previous = MDC.getCopyOfContextMap();
                try {
                    if (context != null) {
                        MDC.setContextMap(context);
                    }
                    runnable.run();
                } finally {
                    // 必须恢复而非直接 clear：线程池的线程会被复用，
                    // 不清会把本次的 traceId 带到下一个任务，日志串号
                    if (previous == null) {
                        MDC.clear();
                    } else {
                        MDC.setContextMap(previous);
                    }
                }
            };
        }
    }

    /**
     * 异步方法抛异常时的兜底处理。
     *
     * <h3>为什么需要单独配置</h3>
     * <p>同步方法抛异常，调用方能 catch。异步方法抛异常时，
     * <b>调用方早已返回，没有任何人能接住</b>——异常默认只是被打印到 stderr，
     * 不进日志文件，出问题几乎无法发现。</p>
     *
     * <p>这里把它转成正式日志，确保写库失败这件事本身留下痕迹。</p>
     */
    @Bean
    public AsyncConfigurer asyncConfigurer() {
        return new AsyncConfigurer() {
            @Override
            public Executor getAsyncExecutor() {
                return operationLogExecutor();
            }

            @Override
            public org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler
            getAsyncUncaughtExceptionHandler() {
                return (throwable, method, params) ->
                        log.error("异步任务执行失败 method={}", method.getName(), throwable);
            }
        };
    }
}
