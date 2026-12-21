package com.certilearn.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.certilearn.system.entity.SysOperationLog;
import org.apache.ibatis.annotations.Mapper;

/**
 * 操作日志数据访问。
 *
 * <p>继承 {@link BaseMapper} 获得单表 CRUD，无需写 SQL。</p>
 *
 * <h3>实际只会用到两个方法</h3>
 * <table border="1">
 *   <tr><th>方法</th><th>谁调用</th><th>说明</th></tr>
 *   <tr><td>{@code insert}</td><td>AOP 切面（异步线程）</td><td>写入一条操作记录</td></tr>
 *   <tr><td>{@code selectPage}</td><td>后台查询接口</td><td>按条件分页查询</td></tr>
 * </table>
 *
 * <p>继承来的 {@code updateById} / {@code deleteById} 不会有人调用——
 * 这张表是 append-only 的，接口层面也不应暴露修改和删除。
 * 需要清理历史数据时，用独立的归档脚本按 {@code created_at} 范围删除，
 * 不通过业务接口。</p>
 */
@Mapper
public interface SysOperationLogMapper extends BaseMapper<SysOperationLog> {
}
