package com.certilearn.system.service;

import com.certilearn.common.result.PageResult;
import com.certilearn.system.dto.SysOperationLogQuery;
import com.certilearn.system.vo.SysOperationLogVO;

/**
 * 操作日志查询服务。
 *
 * <h3>与 {@code common.logging.OperationLogService} 的区别</h3>
 * <table border="1">
 *   <tr><th>接口</th><th>职责</th><th>调用方</th></tr>
 *   <tr><td>{@code common.logging.OperationLogService}</td>
 *       <td><b>写</b>：异步落库</td><td>AOP 切面</td></tr>
 *   <tr><td>本接口</td><td><b>读</b>：分页查询、详情</td><td>后台管理界面</td></tr>
 * </table>
 *
 * <p>两个接口都叫 OperationLogService，靠包名和 {@code Sys} 前缀区分。
 * 之所以不合并：写入要异步且吞异常，查询要同步且正常抛异常，
 * 两者的失败处理策略完全相反。</p>
 *
 * <h3>为什么没有增删改</h3>
 * <p>操作日志是 append-only 的审计数据。允许修改就失去了作为证据的价值。
 * 需要清理历史数据时用独立的归档脚本按时间范围删除，不通过接口。</p>
 */
public interface SysOperationLogService {

    /**
     * 分页查询操作日志。
     *
     * <p>返回的 VO <b>不含</b> {@code requestParams} 和 {@code userAgent}——
     * 这两个字段可能很长，列表页不需要。要看详情调 {@link #detail(Long)}。</p>
     *
     * @param query 查询条件
     * @return 分页结果
     */
    PageResult<SysOperationLogVO> page(SysOperationLogQuery query);

    /**
     * 查询单条详情。
     *
     * <p>返回的 VO 含完整的 {@code requestParams} 和 {@code userAgent}。</p>
     *
     * @param id 日志ID
     * @return 详情
     * @throws com.certilearn.common.exception.BizException 记录不存在时
     */
    SysOperationLogVO detail(Long id);
}
