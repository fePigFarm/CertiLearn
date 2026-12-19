package com.certilearn.system.service;

import com.certilearn.common.result.PageResult;
import com.certilearn.system.dto.SysPermissionQuery;
import com.certilearn.system.vo.SysPermissionAdminVO;

/**
 * 权限查询服务。
 *
 * <h3>为什么只有查询，没有增删改</h3>
 * <p>权限码（{@code code}）是<b>开发时硬编码在后端注解里</b>的：</p>
 * <pre>{@code
 * @PreAuthorize("hasAuthority('exam:project:add')")
 * }</pre>
 *
 * <p>如果允许运营在界面上：</p>
 * <ul>
 *   <li><b>新增</b> {@code exam:project:export} → 代码里没有任何注解引用它，
 *       这个权限是「死的」，授给角色也不产生任何效果</li>
 *   <li><b>删除</b> {@code exam:project:add} → 代码里的注解还在，
 *       但没人能拥有这个权限了，<b>所有新增接口都会 403</b></li>
 *   <li><b>改 code</b> → 等同于「删旧的 + 加新的」，两种问题同时出现</li>
 * </ul>
 *
 * <p>所以权限必须与代码同步发布。管理界面只提供「查看有哪些权限」
 * 和「把权限授给角色」（后者在角色模块实现）。</p>
 *
 * <h3>为什么需要 Service 层而不是 Controller 直接调 Mapper</h3>
 * <p>本模块的业务逻辑确实很薄（查库 → 转 VO），但仍需要 Service：</p>
 * <ol>
 *   <li><b>聚合多个数据源</b>：每个权限要带 {@code roleCount}（被多少角色使用），
 *       这个数据来自另一张表，需要组装</li>
 *   <li><b>隔离变化</b>：将来权限数量增长到需要缓存时，只需改 Service，
 *       Controller 不动</li>
 *   <li><b>可测试</b>：Service 可以脱离 HTTP 层做单元测试</li>
 * </ol>
 */
public interface SysPermissionService {

    /**
     * 分页查询权限列表。
     *
     * <p>每条记录会附带 {@code roleCount}：被多少个角色使用。
     * 这个数字让管理员判断「改动这个权限会影响多少角色」。</p>
     *
     * @param query 查询条件
     * @return 分页结果
     */
    PageResult<SysPermissionAdminVO> page(SysPermissionQuery query);

    /**
     * 查询权限详情。
     *
     * @param id 权限ID
     * @return 权限详情，含 {@code roleCount}
     * @throws com.certilearn.common.exception.BizException 权限不存在时抛 404
     */
    SysPermissionAdminVO detail(Long id);
}
