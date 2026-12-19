package com.certilearn.system.service;

import com.certilearn.common.result.PageResult;
import com.certilearn.system.dto.SysRoleQuery;
import com.certilearn.system.dto.SysRoleSaveDTO;
import com.certilearn.system.vo.SysRoleAdminVO;

import java.util.List;

/**
 * 角色管理服务。
 *
 * <h3>本模块最关键的约束：改权限必须清会话</h3>
 * <p>权限码存在 Redis 会话里（{@code auth:session:{userId}}），不在 JWT 里。
 * 改了 {@code sys_role_permission} 之后，已有会话中的权限码仍是旧的。</p>
 *
 * <p>所以 {@link #update} 和 {@link #assignPermissions} 必须：</p>
 * <pre>
 * ① 更新数据库
 * ② 查出该角色下所有 userId（sys_user_role）
 * ③ 逐个删除 Redis 会话 auth:session:{userId}
 * ④ 这些用户下次请求 → 401 → 重新登录 → 拿到新权限
 * </pre>
 *
 * <p>漏掉第 ③ 步的后果：用户继续用旧权限操作，最长持续 2 小时（会话 TTL）。</p>
 *
 * <p>这是「权限立即生效」的唯一实现方式。JWT 本身无法作废，
 * 能作废的只有服务端的会话记录。</p>
 */
public interface SysRoleService {

    /**
     * 分页查询角色列表。
     *
     * <p>每条记录附带：</p>
     * <ul>
     *   <li>{@code permissionIds}：已分配的权限ID，用于编辑时回显勾选状态</li>
     *   <li>{@code userCount}：使用该角色的用户数，用于删除前的提示</li>
     * </ul>
     *
     * @param query 查询条件
     * @return 分页结果
     */
    PageResult<SysRoleAdminVO> page(SysRoleQuery query);

    /**
     * 查询全部启用角色（不分页）。
     *
     * <p>用于用户管理页的角色多选框。角色数量通常不多（十几个），
     * 一次拉全量比「每次打开弹窗查一次」简单。</p>
     *
     * <p>只返回 {@code status = ENABLED} 的角色——停用的角色不应该被分配给新用户。</p>
     *
     * @return 角色列表；无数据时返回空列表
     */
    List<SysRoleAdminVO> listAll();

    /**
     * 查询角色详情。
     *
     * @param id 角色ID
     * @return 角色详情，含 {@code permissionIds} 与 {@code userCount}
     * @throws com.certilearn.common.exception.BizException 角色不存在时抛 404
     */
    SysRoleAdminVO detail(Long id);

    /**
     * 新建角色。
     *
     * <p>同时写入 {@code sys_role} 和 {@code sys_role_permission}。
     * 两步操作在一个事务里，任一步失败都回滚。</p>
     *
     * <p>新建角色<b>不需要</b>清会话——还没有用户拥有这个角色。</p>
     *
     * @param dto 角色信息
     * @return 新建角色的ID
     * @throws com.certilearn.common.exception.BizException 编码重复时抛 409
     */
    Long create(SysRoleSaveDTO dto);

    /**
     * 修改角色。
     *
     * <p>行为约定：</p>
     * <ul>
     *   <li>{@code code} 被忽略——编码创建后不可变</li>
     *   <li>{@code permissionIds} 为 {@code null} 时不动权限；
     *       为数组时覆盖式更新</li>
     *   <li><b>权限有变化时清理该角色下所有用户的 Redis 会话</b></li>
     * </ul>
     *
     * @param id  角色ID
     * @param dto 角色信息
     * @throws com.certilearn.common.exception.BizException 角色不存在时抛 404
     */
    void update(Long id, SysRoleSaveDTO dto);

    /**
     * 删除角色（逻辑删除）。
     *
     * <p><b>删除前必须检查是否有用户在用</b>：</p>
     * <ul>
     *   <li>有用户时拒绝（409），提示「该角色下有 N 个用户，请先解除关联」</li>
     *   <li>无用户时允许删除</li>
     * </ul>
     *
     * <p>为什么不允许直接删：用户失去角色后会静默地丢失权限，
     * 而管理员可能不知道这些用户是谁。先解除关联能让管理员明确知道影响范围。</p>
     *
     * <p>删除时同时清理 {@code sys_role_permission} 关联——
     * 逻辑删除的角色，其权限关联不应该继续存在。</p>
     *
     * @param id 角色ID
     * @throws com.certilearn.common.exception.BizException 角色不存在抛 404，有用户时抛 409
     */
    void delete(Long id);

    /**
     * 给角色分配权限（覆盖式）。
     *
     * <p>与 {@link #update} 的区别：本方法只动权限，不动角色本身的字段。
     * 前端「分配权限」弹窗用这个接口，避免误改名称。</p>
     *
     * <p><b>必须清理该角色下所有用户的 Redis 会话。</b></p>
     *
     * @param id            角色ID
     * @param permissionIds 权限ID列表；空数组表示清空
     * @throws com.certilearn.common.exception.BizException 角色不存在时抛 404
     */
    void assignPermissions(Long id, List<Long> permissionIds);
}
