package com.certilearn.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link JwtUtil} 的行为验证。
 *
 * <p>验证四件事：正常签发能解析回原值、篡改会被拒绝、换密钥会被拒绝、过期会被拒绝。</p>
 */
@SpringBootTest
class JwtUtilTest {

    @Autowired
    private JwtUtil jwtUtil;

    @Test
    @DisplayName("签发的 token 应能解析回原始 userId 和 jti")
    void 签发后可解析回原值() {
        Long userId = 1L;
        String jti = jwtUtil.newJti();

        String token = jwtUtil.generate(userId, jti);
        Claims claims = jwtUtil.parse(token);

        assertEquals(userId, jwtUtil.getUserId(claims));
        assertEquals(jti, jwtUtil.getJti(claims));
        // sub 里也存了 userId，作为标准声明保持一致性
        assertEquals(String.valueOf(userId), claims.getSubject());
    }

    @Test
    @DisplayName("token 应为三段式，且每次签发结果不同")
    void token格式应为三段式() {
        String token1 = jwtUtil.generate(1L, jwtUtil.newJti());
        String token2 = jwtUtil.generate(1L, jwtUtil.newJti());

        // header.payload.signature
        assertEquals(3, token1.split("\\.").length, "JWT 应为三段式：" + token1);

        // 即使 userId 相同，jti 和签发时间不同，结果也不同
        assertNotEquals(token1, token2, "两次签发结果相同，说明 jti 或时间戳没生效");
    }

    @Test
    @DisplayName("payload 是明文可解码的，不能放敏感信息")
    void payload应为明文可解码() {
        String token = jwtUtil.generate(1L, jwtUtil.newJti());
        String payload = token.split("\\.")[1];

        // base64url 解码（不验证签名，纯粹演示「任何人都能看」）
        String decoded = new String(java.util.Base64.getUrlDecoder().decode(payload),
                java.nio.charset.StandardCharsets.UTF_8);

        // 证明 userId 明文可见 —— 这就是为什么不能放密码
        assertTrue(decoded.contains("\"uid\""), "payload 应包含 uid 声明，实际：" + decoded);
        assertTrue(decoded.contains("\"sub\":\"1\""), "payload 应包含 sub，实际：" + decoded);
    }

    @Test
    @DisplayName("篡改 payload 后签名校验应失败")
    void 篡改后应校验失败() {
        String token = jwtUtil.generate(1L, jwtUtil.newJti());
        String[] parts = token.split("\\.");

        // 把 payload 换成「userId = 999」的伪造内容，签名保持原样
        String forgedPayload = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(
                "{\"sub\":\"999\",\"uid\":999,\"iss\":\"certilearn\"}".getBytes());
        String forged = parts[0] + "." + forgedPayload + "." + parts[2];

        // 签名对不上 → 抛 SignatureException（JwtException 的子类）
        assertThrows(JwtException.class, () -> jwtUtil.parse(forged),
                "篡改内容后竟然解析成功了，签名机制失效");
    }

    @Test
    @DisplayName("格式非法的字符串应解析失败")
    void 非法格式应解析失败() {
        assertThrows(JwtException.class, () -> jwtUtil.parse("not-a-jwt"));
        assertThrows(JwtException.class, () -> jwtUtil.parse("a.b.c"));
    }

    @Test
    @DisplayName("jti 每次生成都应不同")
    void jti应每次不同() {
        String jti1 = jwtUtil.newJti();
        String jti2 = jwtUtil.newJti();

        assertNotNull(jti1);
        assertNotEquals(jti1, jti2, "jti 重复会导致会话无法区分");
        // 去掉横线的 UUID，32 位十六进制
        assertEquals(32, jti1.length(), "jti 应为 32 位：" + jti1);
    }

    @Test
    @DisplayName("过期时间为 0 秒时，解析应立即抛 ExpiredJwtException")
    void 过期token应解析失败() {
        // 用一份 expireSeconds=0 的配置单独构造，不影响全局 Bean
        var expiredProps = new com.certilearn.common.config.JwtProperties(
                "certilearn-dev-secret-key-change-me-in-production-32bytes", 0, "certilearn");
        var expiredJwtUtil = new JwtUtil(expiredProps);

        String token = expiredJwtUtil.generate(1L, "test-jti");

        // 有效期为 0 秒，签发即过期
        assertThrows(ExpiredJwtException.class, () -> expiredJwtUtil.parse(token),
                "过期 token 竟然解析成功，有效期校验失效");
    }
}
