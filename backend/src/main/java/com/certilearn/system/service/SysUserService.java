package com.certilearn.system.service;

import com.certilearn.common.result.PageResult;
import com.certilearn.system.dto.SysUserQuery;
import com.certilearn.system.dto.SysUserSaveDTO;
import com.certilearn.system.vo.SysUserAdminVO;

import java.util.List;

/**
 * 后台用户管理服务。
 *
 * <h3>三个必须处理的特殊规则</h3>
 * <ol>
 *   <li><b>密码可选</b>：新增必填（要 encode），修改可空（空 = 不改）</li>
 *   <li><b>不能删除自己</b>：管理员删掉自己会立刻失去所有权限，
 *       而系统里可能没有其他人能恢复</li>
 *   <li><b>改角色/禁用账号要清会话</b>：用户的权限变了，旧会话里的权限码失效</li>
 * </ol>
 *
 * <h3>为什么改角色要清会话</h3>
 * <p>与角色模块同一个道理：权限码存在 Redis 会话里，不在 JWT 里。</p>
 *
 * <p>用户 A 的角色从「运营」改成「管理员」后：</p>
 * <ul>
 *   <li>数据库变了</li>
 *   <li>但 Redis 会话里的权限码还是「运营」的</li>
 *   <li>A 继续用旧权限操作，最长持续 2 小时</li>
 * </ul>
 *
 * <p>所以必须删掉 A 的会话，让他重新登录拿到新权限。</p>
 *
 * <h3>为什么禁用账号也要清会话</h3>
 * <p>禁用后如果不清会话，用户仍能用手上的 token 继续操作——
 * 因为过滤器只检查会话是否存在，不检查账号状态。</p>
 *
 * <p>清会话后，下一个请求就查不到会话，立即 401。</p>
 */
public interface SysUserService {

    /**
     * 分页查询用户列表。
     *
     * <p>每条记录附带 {@code roleIds} 和 {@code roleNames}：</p>
     * <ul>
     *   <li>{@code roleIds}：用于编辑时回显多选框</li>
     *   <li>{@code roleNames}：用于列表展示，避免前端自己关联</li>
     * </ul>
     *
     * @param query 查询条件
     * @return 分页结果，不含密码哈希
     */
    PageResult<SysUserAdminVO> page(SysUserQuery query);

    /**
     * 查询用户详情。
     *
     * @param id 用户ID
     * @return 用户详情，不含密码哈希
     * @throws com.certilearn.common.exception.BizException 用户不存在时抛 404
     */
    SysUserAdminVO detail(Long id);

    /**
     * 新建用户。
     *
     * <p>密码必填，会 {@code BCryptPasswordEncoder.encode()} 后入库。
     * 同时写入 {@code sys_user_role} 关联（若指定了角色）。</p>
     *
     * @param dto 用户信息
     * @return 新建用户的ID
     * @throws com.certilearn.common.exception.BizException
     *         账号重复时抛 409，密码为空时抛 400
     */
    Long create(SysUserSaveDTO dto);

    /**
     * 修改用户。
     *
     * <p>行为约定：</p>
     * <ul>
     *   <li>{@code username} 被忽略——账号不可变</li>
     *   <li>{@code password} 为空表示不修改密码；有值时 encode 后覆盖</li>
     *   <li>{@code roleIds} 为 {@code null} 时不动角色；为数组时覆盖式更新</li>
     *   <li><b>角色有变化或状态改为 DISABLED 时，清理该用户的 Redis 会话</b></li>
     * </ul>
     *
     * @param id  用户ID
     * @param dto 用户信息
     * @throws com.certilearn.common.exception.BizException 用户不存在时抛 404
     */
    void update(Long id, SysUserSaveDTO dto);

    /**
     * 删除用户（逻辑删除）。
     *
     * <p><b>不能删除自己</b>：管理员删掉自己会立刻失去权限，
     * 而系统里可能没有其他人能恢复。所以需要传入当前操作人ID做检查。</p>
     *
     * <p>删除时同时清理该用户的 Redis 会话——账号没了，会话不应该继续存在。</p>
     *
     * @param id            要删除的用户ID
     * @param currentUserId 当前操作人ID
     * @throws com.certilearn.common.exception.BizException
     *         用户不存在抛 404，删除自己抛 400
     */
    void delete(Long id, Long currentUserId);

    /**
     * 给用户分配角色（覆盖式）。
     *
     * <p>与 {@link #update} 的区别：本方法只动角色，不动用户本身的字段。</p>
     *
     * <p><b>必须清理该用户的 Redis 会话</b>——角色变了，权限也变了。</p>
     *
     * @param id      用户ID
     * @param roleIds 角色ID列表；空数组表示清空
     * @throws com.certilearn.common.exception.BizException 用户不存在时抛 404
     */
    void assignRoles(Long id, List<Long> roleIds);

    /**
     * 更新当前登录人的头像。
     *
     * <h3>为什么参数是"当前用户ID"而不是"目标用户ID"</h3>
     * <p>头像只能改自己的。如果把接口设计成 {@code updateAvatar(Long userId, ...)}，
     * 前端就有能力改别人的头像——这属于越权。所以由 Controller 从
     * {@code SecurityContext} 取出 userId 传进来，前端无法指定。</p>
     *
     * <h3>内部流程</h3>
     * <ol>
     *   <li>校验文件（大小、扩展名、MIME、文件头）</li>
     *   <li>存新文件，拿到相对路径</li>
     *   <li>更新 {@code sys_user.avatar}</li>
     *   <li>删除旧头像文件（失败只记日志，不影响结果）</li>
     * </ol>
     *
     * <p><b>顺序不能变</b>：先删旧再写新，一旦写新失败，用户头像就丢了。</p>
     *
     * @param userId 当前登录用户ID
     * @param file   上传的图片
     * @return 新的头像相对路径
     * @throws com.certilearn.common.exception.BizException 文件校验失败或用户不存在
     */
    String updateAvatar(Long userId, org.springframework.web.multipart.MultipartFile file);
}
