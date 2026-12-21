package com.certilearn.common.logging;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 操作日志标记。贴在<b>需要留痕的 Service 方法</b>上，由
 * {@link OperationLogAspect} 拦截并记录。
 *
 * <h3>为什么用注解，而不是在方法里写 log 代码</h3>
 * <pre>
 * 不用注解：每个要记录的方法里加 10 行采集代码
 *           → 业务逻辑和审计逻辑混在一起
 *           → 改采集字段要改几十个方法
 *
 * 用注解：  方法上贴一行 @OperationLog(operation = "新增考试项目")
 *           → 业务代码只表达业务
 *           → 采集逻辑集中在切面里，改一处全生效
 * </pre>
 *
 * <h3>为什么贴在 Service 而不是 Controller</h3>
 * <table border="1">
 *   <tr><th>位置</th><th>问题</th></tr>
 *   <tr><td>Controller</td><td>只能看到「接口被调用」，看不到业务是否真的成功；
 *       Service 内部调 Service（如授权后清会话）也抓不到</td></tr>
 *   <tr><td>Service</td><td>这里是业务边界。方法正常返回 = 业务成功，
 *       抛异常 = 业务失败，结果判断最准确</td></tr>
 * </table>
 *
 * <h3>只贴写操作</h3>
 * <p>查询（列表、详情）不要贴。原因：量太大（每次翻页都是一条），且没有审计价值。
 * 只有「导出」这类敏感查询才值得记录。</p>
 *
 * <h3>使用示例</h3>
 * <pre>{@code
 * @OperationLog(
 *     module = "exam",
 *     operation = "新增考试项目",
 *     type = OperationType.CREATE,
 *     targetType = "exam_project"
 * )
 * public Long create(ExamProjectSaveDTO dto) { ... }
 * }</pre>
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface OperationLog {

    /**
     * 所属模块，如 {@code exam} / {@code system} / {@code order}。
     *
     * <p>对应表的 {@code module} 列，用于「考试模块最近的操作」这类按模块筛选的查询。</p>
     */
    String module();

    /**
     * 操作描述，写给人看的中文，如「新增考试项目」「给角色授权」。
     *
     * <p>对应表的 {@code operation} 列。这句描述会直接显示在后台的操作日志列表里，
     * 所以要说清「做了什么」，不要只写方法名。</p>
     */
    String operation();

    /**
     * 操作类型，用于机器筛选和统计。
     *
     * <p>默认 {@link OperationType#OTHER}，避免忘记填写时编译不过。</p>
     */
    OperationType type() default OperationType.OTHER;

    /**
     * 操作对象的表名，如 {@code exam_project}。
     *
     * <p>与运行时解析出的对象ID 配合，可以反查「这条数据被谁改过」。</p>
     *
     * <p>留空表示这次操作没有明确的对象（如登出）。</p>
     */
    String targetType() default "";

    /**
     * 是否记录请求参数。
     *
     * <p>默认 {@code true}。参数体积大或含大量无关字段时可以关掉，
     * 比如批量导入这种一次传几千条的场景。</p>
     *
     * <p><b>无论是否开启，敏感字段都会被脱敏</b>——脱敏是强制行为，不受这个开关影响。</p>
     */
    boolean saveParams() default true;

    /**
     * 操作类型枚举。
     *
     * <p>存库时用 {@code name()}（如 {@code CREATE}），不用序号——
     * 序号会随枚举顺序调整而变化，历史数据就对不上了。</p>
     */
    enum OperationType {
        /** 新增 */
        CREATE,
        /** 修改 */
        UPDATE,
        /** 删除 */
        DELETE,
        /** 授权：分配角色、分配权限 */
        GRANT,
        /** 登录 */
        LOGIN,
        /** 登出 */
        LOGOUT,
        /** 导出 */
        EXPORT,
        /** 其他，未分类的写操作 */
        OTHER
    }
}
