package com.certilearn.system.service;

import com.certilearn.system.dto.LoginDTO;
import com.certilearn.system.vo.LoginVO;

/**
 * 认证服务。
 *
 * <p>当前只有登录。后续会补充登出、刷新 token、修改密码等方法。</p>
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
}
