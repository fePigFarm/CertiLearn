package com.certilearn.security;

import java.io.Serializable;
import java.util.List;

/**
 * Redis 中存储的登录会话。
 *
 * <p>与 JWT 的分工：</p>
 * <ul>
 *   <li><b>JWT</b> 存在客户端，携带 {@code userId + jti}，用于证明「这串 token 是我签发的」</li>
 *   <li><b>本对象</b> 存在服务端 Redis，携带 {@code jti + 权限码}，用于回答
 *       「这次登录还有效吗」「他能做什么」</li>
 * </ul>
 *
 * <p>为什么不把权限码放进 JWT：JWT 签发后无法作废，权限写进去后改权限要等 token 过期才生效。
 * 放 Redis 则重写这一条记录即可立即生效。</p>
 *
 * <p>为什么需要 {@code jti}：同一账号可能多次登录。服务端只保留最新一次，
 * 旧 token 的 jti 与新会话不匹配，据此判定为已失效（即「被顶下线」）。</p>
 *
 * <p><b>为什么实现 Serializable</b>：Spring Data Redis 默认用 JDK 序列化，
 * 对象必须可序列化，否则写入时抛 {@code SerializationException}。
 * 后续若改用 JSON 序列化则不需要，但保留接口无副作用。</p>
 *
 * @param jti         本次登录的唯一标识，与 JWT 中的 {@code jti} 声明比对
 * @param permissions 权限码列表，如 {@code ["exam:project:add", ...]}
 */
public record LoginSession(
        String jti,
        List<String> permissions
) implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 判断给定 jti 是否为当前有效会话。
     *
     * @param candidate 从 JWT 中解析出的 jti
     * @return true 表示匹配，token 仍有效
     */
    public boolean matchesJti(String candidate) {
        return jti != null && jti.equals(candidate);
    }
}
