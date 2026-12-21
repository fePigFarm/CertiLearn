package com.certilearn.system.service.impl;

import com.certilearn.common.logging.OperationLogService;
import com.certilearn.system.entity.SysOperationLog;
import com.certilearn.system.entity.SysUser;
import com.certilearn.system.mapper.SysOperationLogMapper;
import com.certilearn.system.mapper.SysUserMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 操作日志写入实现。
 *
 * <h3>三件事同时发生，缺一不可</h3>
 * <table border="1">
 *   <tr><th>机制</th><th>解决什么</th><th>去掉会怎样</th></tr>
 *   <tr><td>{@code @Async}</td><td>不占用请求线程</td><td>接口多等一次数据库写入</td></tr>
 *   <tr><td>{@code REQUIRES_NEW}</td><td>不受业务事务影响</td><td>业务回滚时日志一起消失</td></tr>
 *   <tr><td>{@code try-catch}</td><td>写日志失败不影响业务</td><td>日志表故障导致业务全部失败</td></tr>
 * </table>
 *
 * <h3>关于 {@code REQUIRES_NEW} 的准确说明</h3>
 * <p>当前 {@code @Async} 已经让本方法跑在<b>另一个线程</b>，而事务是绑定线程的，
 * 所以新线程里本来就没有事务上下文，此时 {@code REQUIRES_NEW} 与默认的
 * {@code REQUIRED} 效果相同。</p>
 *
 * <p>仍然显式写 {@code REQUIRES_NEW} 是为了<b>防回归</b>：将来如果有人去掉
 * {@code @Async}（比如为了调试），或改成同步调用，本方法会被卷进业务事务，
 * 那时日志就会跟着业务一起回滚，而这个问题极难发现。写死在注解里更安全。</p>
 *
 * <h3>为什么不把 {@code @Async} 和 {@code @Transactional} 写在一个方法上会失效</h3>
 * <p>两个注解都靠 Spring 代理实现，同一个方法上是可以共存的：
 * 代理先切到异步线程，再在新线程里开事务。顺序由 Spring 内部保证，
 * 不需要手动拆分。但如果写成「同类内部调用」（{@code this.saveAsync()}），
 * 两个注解<b>都会失效</b>，因为绕过了代理。</p>
 */
@Service
public class OperationLogServiceImpl implements OperationLogService {

    private static final Logger log = LoggerFactory.getLogger(OperationLogServiceImpl.class);

    private final SysOperationLogMapper operationLogMapper;
    private final SysUserMapper sysUserMapper;

    public OperationLogServiceImpl(SysOperationLogMapper operationLogMapper,
                                   SysUserMapper sysUserMapper) {
        this.operationLogMapper = operationLogMapper;
        this.sysUserMapper = sysUserMapper;
    }

    /**
     * 异步写入。整个方法体被 try-catch 包住，绝不向外抛异常。
     *
     * <p><b>为什么必须吞掉所有异常</b>：调用方是 AOP 切面，它正处在业务方法的
     * {@code finally} 块里。如果这里抛异常，会覆盖掉业务原本的返回值或异常，
     * 导致「业务成功但接口报错」这种更严重的问题。</p>
     *
     * <p>吞掉不等于忽略：失败时打 ERROR 日志，运维能从日志文件发现。</p>
     */
    @Async(com.certilearn.common.config.AsyncConfig.OPERATION_LOG_EXECUTOR)
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    @Override
    public void saveAsync(OperationLogRecord record) {
        try {
            SysOperationLog entity = toEntity(record);
            operationLogMapper.insert(entity);
            // debug 级别：确认写入成功，同时验证异步线程的 MDC 是否带上了 traceId。
            // 生产环境 com.certilearn 是 info，这行不会输出
            log.debug("操作日志已写入 id={} module={} operation={}",
                    entity.getId(), record.module(), record.operation());
        } catch (Exception e) {
            // 这里不能 rethrow。审计日志写失败是次要故障，
            // 让它升级成业务故障就本末倒置了
            log.error("操作日志写入失败 module={} operation={} traceId={}",
                    record.module(), record.operation(), record.traceId(), e);
        }
    }

    /**
     * 把跨层传输对象转成实体，并补齐 username。
     *
     * <h3>为什么 username 在这里查，不在切面里查</h3>
     * <p>切面在 {@code common} 包，不能依赖 {@code SysUserMapper}。
     * 而且这一步会多一次数据库查询，放在异步线程里做才不影响接口响应。</p>
     *
     * <h3>为什么查不到也不报错</h3>
     * <p>用户可能刚被删除。此时 username 留空，日志仍然要写——
     * <b>操作已经发生了，不能因为查不到名字就不记录</b>。</p>
     */
    private SysOperationLog toEntity(OperationLogRecord record) {
        SysOperationLog entity = new SysOperationLog();
        entity.setTraceId(record.traceId());
        entity.setUserId(record.userId());
        entity.setUsername(resolveUsername(record.userId()));
        entity.setModule(record.module());
        entity.setOperation(record.operation());
        entity.setOperationType(record.operationType());
        entity.setTargetType(emptyToNull(record.targetType()));
        entity.setHttpMethod(record.httpMethod());
        entity.setRequestUri(record.requestUri());
        entity.setRequestParams(record.requestParams());
        entity.setResult(record.result());
        entity.setErrorMsg(truncate(record.errorMsg(), 1000));
        entity.setIp(record.ip());
        entity.setUserAgent(truncate(record.userAgent(), 500));
        entity.setCostMs(record.costMs());
        // createdAt 不设置：由数据库 DEFAULT CURRENT_TIMESTAMP(3) 填充
        return entity;
    }

    /**
     * 按 userId 查账号名，作为快照存入日志。
     *
     * <p>查询带逻辑删除条件（MyBatis-Plus 自动追加 {@code deleted = 0}），
     * 已删除的用户查不到，返回 {@code null}。</p>
     */
    private String resolveUsername(Long userId) {
        if (userId == null) {
            return null;
        }
        try {
            SysUser user = sysUserMapper.selectById(userId);
            return user == null ? null : user.getUsername();
        } catch (Exception e) {
            // 查名字失败不能导致整条日志写不进去
            log.debug("查询操作人账号失败 userId={}", userId, e);
            return null;
        }
    }

    /**
     * 截断超长字符串。
     *
     * <p>数据库列有长度限制，超长会抛 {@code DataTooLongException}，
     * 导致整条日志写不进去。异常信息来自第三方库，长度不可控，必须截断。</p>
     */
    private String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }

    /** 空串转 null。数据库里 NULL 和 '' 语义不同，空串统一存 NULL 更规范 */
    private String emptyToNull(String value) {
        return value == null || value.isEmpty() ? null : value;
    }
}
