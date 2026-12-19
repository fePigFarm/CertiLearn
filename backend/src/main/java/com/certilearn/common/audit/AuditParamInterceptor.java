package com.certilearn.common.audit;

import org.apache.ibatis.executor.Executor;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.mapping.SqlCommandType;
import org.apache.ibatis.plugin.Interceptor;
import org.apache.ibatis.plugin.Intercepts;
import org.apache.ibatis.plugin.Invocation;
import org.apache.ibatis.plugin.Signature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;

/**
 * 手写 SQL 的审计字段填充拦截器。
 *
 * <h3>为什么需要它</h3>
 * <p>{@link AuditMetaObjectHandler} 只对 {@code BaseMapper} 的内置方法生效。
 * 手写 SQL（XML 的 {@code <insert>}、{@code @Insert} 注解）完全绕过 MyBatis-Plus，
 * 需要单独处理。</p>
 *
 * <h3>工作原理</h3>
 * <p>拦截 MyBatis 的 {@code Executor.update} 方法（insert / update / delete 都走它），
 * 在执行前把当前用户塞进参数 Map：</p>
 * <pre>
 * ① 判断 SQL 类型是否为 INSERT 或 UPDATE
 * ② 取当前登录用户ID
 * ③ 把 createdBy / updatedBy 放进参数 Map
 * ④ 继续执行原 SQL
 * </pre>
 *
 * <h3>为什么往参数 Map 里塞值能生效</h3>
 * <p>MyBatis 用 {@code @Param} 时，参数被包装成 {@code ParamMap}
 * （继承 {@code HashMap}，<b>可变</b>）。往里面额外放 key 后：</p>
 * <ul>
 *   <li>SQL 里写了 {@code #{createdBy}} → 能取到值，生效</li>
 *   <li>SQL 里没写 → 多余的 key 被忽略，<b>不会报错</b></li>
 * </ul>
 *
 * <p>所以手写 SQL 只需要在语句里引用 {@code #{createdBy}} / {@code #{updatedBy}}，
 * <b>调用方代码不用改</b>。</p>
 *
 * <h3>使用示例</h3>
 * <pre>{@code
 * @Insert("INSERT INTO exam_project (id, name, created_by, updated_by) " +
 *         "VALUES (#{id}, #{name}, #{createdBy}, #{updatedBy})")
 * int insertWithAudit(@Param("id") Long id, @Param("name") String name);
 * }</pre>
 *
 * <h3>局限性</h3>
 * <ul>
 *   <li>只支持单参数为 {@code Map} 的情况（{@code @Param} 或多参数）。
 *       单个实体对象参数不走 Map，需要改用 {@code BaseMapper} 或手动赋值。</li>
 *   <li>UPDATE 语句里如果没写 {@code updated_by = #{updatedBy}}，仍然不会更新——
 *       拦截器只提供值，不会改写 SQL。</li>
 * </ul>
 */
@Intercepts(@Signature(
        type = Executor.class,
        method = "update",
        args = {MappedStatement.class, Object.class}
))
public class AuditParamInterceptor implements Interceptor {

    private static final Logger log = LoggerFactory.getLogger(AuditParamInterceptor.class);

    private static final String PARAM_CREATED_BY = "createdBy";
    private static final String PARAM_UPDATED_BY = "updatedBy";

    @Override
    @SuppressWarnings("unchecked")
    public Object intercept(Invocation invocation) throws Throwable {
        Object[] args = invocation.getArgs();
        MappedStatement ms = (MappedStatement) args[0];
        Object parameter = args[1];

        SqlCommandType commandType = ms.getSqlCommandType();
        boolean isInsert = commandType == SqlCommandType.INSERT;
        boolean isUpdate = commandType == SqlCommandType.UPDATE;

        if (!isInsert && !isUpdate) {
            // DELETE 不需要审计字段
            return invocation.proceed();
        }

        Long userId = CurrentUserHolder.getUserId();

        // MyBatis 的 @Param 参数是 ParamMap（HashMap 子类），可以往里塞值。
        // 单个实体对象参数不是 Map，跳过（那种情况应该用 BaseMapper）
        if (parameter instanceof Map<?, ?> rawMap) {
            Map<String, Object> paramMap = (Map<String, Object>) rawMap;

            // INSERT 时两个字段都填；UPDATE 时只填 updatedBy。
            //
            // 注意：即使 userId 为 null 也必须 put —— 手写 SQL 里写了 #{createdBy}
            // 时，Map 里没有这个 key 会抛 BindingException。
            // 放进 null 值则能正常执行，字段留空。
            if (isInsert) {
                // 用 putIfAbsent：如果调用方显式传了值，不覆盖
                paramMap.putIfAbsent(PARAM_CREATED_BY, userId);
            }
            paramMap.putIfAbsent(PARAM_UPDATED_BY, userId);

            if (userId != null) {
                log.debug("手写 SQL 审计字段已注入 id={} type={} userId={}",
                        ms.getId(), commandType, userId);
            }
        }

        return invocation.proceed();
    }
}
