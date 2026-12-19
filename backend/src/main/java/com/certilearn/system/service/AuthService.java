package com.certilearn.system.service;

import com.certilearn.system.dto.LoginDTO;
import com.certilearn.system.dto.RegisterDTO;
import com.certilearn.system.vo.LoginVO;
import com.certilearn.system.vo.MeVO;

import java.util.List;

/**
 * 认证服务。
 *
 * <p>包含登录与注册。后续会补充登出、刷新 token、修改密码等方法。</p>
 */
public interface AuthService {

    /**
     * 账号密码登录。
     *
     * <p>成功时签发 JWT 并写入 Redis 会话，返回 token 及权限码列表。</p>
     *
     * @param dto 登录请求（账号 + 明文密码）
     * @return 登录结果，含 token、有效期、用户信息、权限码
     * @throws com.certilearn.common.exception.BizException
     *         账号或密码错误、账号被禁用时抛出，状态码 401
     */
    LoginVO login(LoginDTO dto);

    /**
     * 注册新账号。
     *
     * <p>流程：校验验证码 → 查重 → BCrypt 编码密码 → 写入 sys_user。</p>
     *
     * <p><b>不返回 token</b>：注册只是建账号，让用户走一次登录流程，
     * 能确认自己记住了密码。</p>
     *
     * <p><b>不分配角色</b>：新用户能登录但没有任何权限，需管理员授权。
     * 如果注册即给管理员角色，任何人都能获得最高权限。</p>
     *
     * @param dto 注册请求
     * @throws com.certilearn.common.exception.BizException
     *         验证码错误（400）、用户名已存在（409）
     */
    void register(RegisterDTO dto);

    /**
     * 获取当前登录者信息。
     *
     * <p><b>与登录的区别</b>：登录是「用密码换 token」，本方法是「用 token 换用户信息」。
     * 它不查 MySQL、不碰 Redis 会话（过滤器已完成），数据全部来自
     * {@code SecurityContext}。</p>
     *
     * <p>前端刷新页面时调用：返回 200 说明 token 仍有效，可直接进首页；
     * 返回 401 说明失效，需跳登录页。</p>
     *
     * <p>顺带返回最新的权限码：管理员改权限后，用户刷新即可看到变化，无需重新登录。</p>
     *
     * @param userId      当前用户ID，来自 {@code SecurityContext}
     * @param permissions 当前权限码，来自 {@code SecurityContext}
     * @return 用户信息；用户已被删除时昵称等字段可能为空
     */
    MeVO me(Long userId, List<String> permissions);

    /**
     * 登出。
     *
     * <p><b>只做一件事：删除 Redis 中的会话。</b></p>
     *
     * <p>为什么不能只让前端删掉本地 token：JWT 是客户端持有的字符串，
     * 服务端无法收回。如果被截获，在过期前仍可用。删掉 Redis 会话后，
     * 下一个请求的过滤器查不到会话，立即返回 401——这才是真正的失效。</p>
     *
     * <p>JWT 本身不做任何处理：它没有「吊销」机制，也不需要。
     * 会话删了，token 就是一张废纸。</p>
     *
     * <p><b>本接口需要认证</b>：{@code userId} 从 {@code SecurityContext} 取。
     * 未登录的人调用会得到 401——这符合语义，登出本来就是「已登录用户的操作」。</p>
     *
     * @param userId 当前用户ID
     */
    void logout(Long userId);
}
