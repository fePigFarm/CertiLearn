package com.certilearn.security;

import com.certilearn.common.config.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

/**
 * JWT 签发与解析。
 *
 * <p>只做两件事：{@link #generate} 签发、{@link #parse} 解析。
 * 不涉及 Redis、不涉及权限判断，保持职责单一，便于单独测试。</p>
 *
 * <p><b>JWT 的 payload 是明文（base64url 编码，不是加密）。</b>
 * 任何人都能解码看到内容，所以这里只放 userId 和 jti，
 * 绝不放密码、手机号等敏感信息。签名的作用仅是防篡改，不是保密。</p>
 */
@Component
public class JwtUtil {

    /** 自定义声明：用户ID。标准声明 sub 也存 userId，这里额外放一份便于业务侧直接取 */
    private static final String CLAIM_USER_ID = "uid";

    private final JwtProperties properties;
    private final SecretKey key;

    public JwtUtil(JwtProperties properties) {
        this.properties = properties;
        // 密钥在这里构造一次，避免每次签发/解析都重新生成。
        // Keys.hmacShaKeyFor 会校验长度：不足 32 字节时直接抛 WeakKeyException。
        this.key = Keys.hmacShaKeyFor(properties.secret().getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 签发 token。
     *
     * @param userId 用户ID，写入 {@code sub} 和自定义声明 {@code uid}
     * @param jti    本次登录的唯一标识。服务端会拿它和 Redis 里存的 jti 比对，
     *               用于实现「登录态被顶替后旧 token 立即失效」
     * @return 三段式 JWT 字符串
     */
    public String generate(Long userId, String jti) {
        Instant now = Instant.now();
        Instant expireAt = now.plusSeconds(properties.expireSeconds());

        return Jwts.builder()
                // sub：标准声明，放主体标识（这里是 userId）
                .subject(String.valueOf(userId))
                // 自定义声明：再放一份 userId，业务代码取值更直观
                .claim(CLAIM_USER_ID, userId)
                // jti：标准声明，本次登录的唯一标识
                .id(jti)
                // iss：标准声明，签发方
                .issuer(properties.issuer())
                // iat：标准声明，签发时间
                .issuedAt(Date.from(now))
                // exp：标准声明，过期时间。解析时 jjwt 会自动校验，过期抛 ExpiredJwtException
                .expiration(Date.from(expireAt))
                // 签名。jjwt 0.12 起算法由 key 类型自动推断，不再需要传 SignatureAlgorithm
                .signWith(key)
                .compact();
    }

    /**
     * 解析并校验 token。
     *
     * <p>这一步会依次校验：签名是否正确、是否过期、签发方是否匹配。
     * 任何一项不通过都会抛 {@link JwtException}。</p>
     *
     * <p><b>注意：验签通过只证明「这串 token 是我签发的、没被改过」，
     * 不能证明「这个用户还有效、还没被禁用」。</b>
     * 后者必须查 Redis 会话，这也是本项目用 JWT + Redis 而非纯 JWT 的原因。</p>
     *
     * @param token JWT 字符串
     * @return 解析出的声明集合
     * @throws JwtException 签名错误、已过期、格式非法等
     */
    public Claims parse(String token) {
        return Jwts.parser()
                // 指定验签密钥。jjwt 0.12 用 verifyWith 替代了旧的 setSigningKey
                .verifyWith(key)
                // 校验 iss 声明。不匹配时抛 IncorrectClaimException
                .requireIssuer(properties.issuer())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /**
     * 从声明中取用户ID。
     *
     * @param claims {@link #parse} 的返回值
     * @return 用户ID
     */
    public Long getUserId(Claims claims) {
        return claims.get(CLAIM_USER_ID, Long.class);
    }

    /**
     * 从声明中取 jti。
     *
     * @param claims {@link #parse} 的返回值
     * @return 本次登录的唯一标识
     */
    public String getJti(Claims claims) {
        return claims.getId();
    }

    /**
     * 生成一个新的 jti（随机 UUID）。
     *
     * <p>每次登录调用一次。它标识「这一次登录」，
     * 用于区分同一账号的不同会话。</p>
     *
     * @return 32 位十六进制字符串
     */
    public String newJti() {
        return UUID.randomUUID().toString().replace("-", "");
    }
}
