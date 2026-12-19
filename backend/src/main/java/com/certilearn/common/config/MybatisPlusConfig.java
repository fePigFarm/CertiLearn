package com.certilearn.common.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.BlockAttackInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.certilearn.common.audit.AuditParamInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MyBatis-Plus 插件配置。
 *
 * <p>注意：MP 3.4 起所有内置插件都不再自动生效，必须在这里显式注册。
 * 没注册时不会报错，但功能静默失效——分页查不出总数、乐观锁拦不住并发覆盖，
 * 这类问题排查成本极高，所以插件配置集中在此类统一管理。</p>
 *
 * <p>以下两个拦截器位于 {@code mybatis-plus-jsqlparser} 依赖中，
 * 而不是 {@code mybatis-plus-core}，这也是项目里单独引入该依赖的原因。</p>
 */
@Configuration
public class MybatisPlusConfig {

    /**
     * 注册 MyBatis-Plus 内部拦截器链。
     *
     * <p>拦截器的执行顺序即此处添加顺序，且有依赖关系时不能乱序：</p>
     * <ul>
     *   <li>分页必须<b>先</b>于防全表攻击。否则分页改写后的 SQL 会重新走一次
     *       全表攻击检测，把合法的分页查询（本身不带 WHERE）误判为攻击</li>
     *   <li>将来若引入多租户（{@code TenantLineInnerInterceptor}），需放在分页<b>之前</b>，
     *       否则 COUNT 语句不会带上租户条件，导致总数统计越权</li>
     * </ul>
     *
     * @return 拦截器链
     */
    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();

        // ① 分页插件
        // 指定 DbType 让 MP 使用对应的分页方言（MySQL 是 LIMIT offset, size）。
        // 不指定时会尝试从连接自动识别，多数据源场景下可能识别错误。
        PaginationInnerInterceptor pagination = new PaginationInnerInterceptor(DbType.MYSQL);
        // 单页最大条数上限。前端若传 pageSize=99999，会被截断为 500，
        // 避免一次查询把整张表捞出来。
        pagination.setMaxLimit(500L);
        // 请求页码大于总页数时，返回最后一页而不是空列表。
        // 常见于"删除最后一页唯一一条数据后，页面仍停留在原页码"的场景。
        pagination.setOverflow(true);
        // 自动优化 COUNT 语句：去掉 ORDER BY（排序不影响总数）。
        // 数据量大时能显著减少 COUNT 的排序开销。
        pagination.setOptimizeJoin(true);
        interceptor.addInnerInterceptor(pagination);

        // ② 防全表更新/删除插件
        // 拦截没有 WHERE 条件的 UPDATE / DELETE，直接抛异常。
        // 这是防止 "UPDATE exam_project SET status = 'X'" 这类手滑操作的最后一道防线。
        // 只拦 update / delete，不影响 select（查询全表通常是有意的）。
        interceptor.addInnerInterceptor(new BlockAttackInnerInterceptor());

        return interceptor;
    }

    /**
     * 手写 SQL 的审计字段填充拦截器。
     *
     * <p><b>为什么单独注册而不是加进 {@link #mybatisPlusInterceptor()}</b>：
     * 那个是 MyBatis-Plus 自己的拦截器链，只能加 {@code InnerInterceptor}。
     * 本拦截器实现的是原生 MyBatis 的 {@code Interceptor} 接口，
     * 直接注册为 Spring Bean 即可被 MyBatis 的 {@code SqlSessionFactory} 自动装配。</p>
     *
     * <p><b>它解决的问题</b>：{@code BaseMapper} 的 insert/update 由
     * {@link com.certilearn.common.audit.AuditMetaObjectHandler} 填充审计字段，
     * 但手写 SQL 绕过 MyBatis-Plus，需要这个拦截器单独处理。</p>
     *
     * <p>手写 SQL 只要在语句里引用 {@code #{createdBy}} / {@code #{updatedBy}}，
     * 调用方代码不用改。</p>
     *
     * @return 审计参数拦截器
     */
    @Bean
    public AuditParamInterceptor auditParamInterceptor() {
        return new AuditParamInterceptor();
    }
}
