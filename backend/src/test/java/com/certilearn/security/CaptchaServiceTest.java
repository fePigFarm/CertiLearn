package com.certilearn.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * {@link CaptchaService} 与验证码接口的验证。
 *
 * <p>验证六件事：生成成功、图片是合法 PNG、校验通过、校验后一次性失效、
 * 大小写不敏感、过期/不存在的 key 返回 false。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
class CaptchaServiceTest {

    @Autowired
    private CaptchaService captchaService;

    @Autowired
    private StringRedisTemplate redis;

    @Autowired
    private MockMvc mockMvc;

    /** 从 Redis 直接读答案，用于测试（生产代码不该这样做） */
    private String readAnswer(String captchaKey) {
        return redis.opsForValue().get("auth:captcha:" + captchaKey);
    }

    @Test
    @DisplayName("生成验证码应返回 key 和合法 PNG 的 base64")
    void 生成应返回图片() {
        CaptchaService.CaptchaResult result = captchaService.generate();

        assertTrue(result.captchaKey() != null && result.captchaKey().length() == 32,
                "key 应为 32 位无横线 UUID，实际：" + result.captchaKey());

        // 解码后应以 PNG 魔数开头：89 50 4E 47
        byte[] bytes = Base64.getDecoder().decode(result.imageBase64());
        assertTrue(bytes.length > 100, "图片应有实际内容，实际字节数：" + bytes.length);
        assertTrue((bytes[0] & 0xFF) == 0x89 && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G',
                "应为 PNG 格式");

        // Redis 里应存了答案，且长度为配置的 4 位
        String answer = readAnswer(result.captchaKey());
        assertTrue(answer != null && answer.length() == 4, "答案应为 4 位，实际：" + answer);
    }

    @Test
    @DisplayName("正确的验证码应校验通过")
    void 正确验证码应通过() {
        CaptchaService.CaptchaResult result = captchaService.generate();
        String answer = readAnswer(result.captchaKey());

        assertTrue(captchaService.verify(result.captchaKey(), answer));
    }

    @Test
    @DisplayName("校验后立即失效，同一验证码不能重复使用")
    void 验证码应一次性() {
        CaptchaService.CaptchaResult result = captchaService.generate();
        String answer = readAnswer(result.captchaKey());

        // 第一次通过
        assertTrue(captchaService.verify(result.captchaKey(), answer));
        // 第二次同一个 key + 正确答案，必须失败
        assertFalse(captchaService.verify(result.captchaKey(), answer),
                "验证码被重复使用，等于没有验证码");
    }

    @Test
    @DisplayName("错误的验证码应校验失败，且同样立即失效")
    void 错误验证码应失败() {
        CaptchaService.CaptchaResult result = captchaService.generate();

        assertFalse(captchaService.verify(result.captchaKey(), "XXXX"));

        // 失败后也被删除，防止在有效期内反复猜
        assertFalse(redis.hasKey("auth:captcha:" + result.captchaKey()),
                "校验失败后也应删除，否则可被暴力尝试");
    }

    @Test
    @DisplayName("校验不区分大小写")
    void 应忽略大小写() {
        CaptchaService.CaptchaResult result = captchaService.generate();
        String answer = readAnswer(result.captchaKey());

        // 反转大小写后提交
        String swapped = answer.chars()
                .mapToObj(c -> String.valueOf((char) c))
                .map(s -> s.equals(s.toLowerCase()) ? s.toUpperCase() : s.toLowerCase())
                .reduce("", String::concat);

        assertTrue(captchaService.verify(result.captchaKey(), swapped),
                "大小写不同应视为相同，实际答案=" + answer + " 提交=" + swapped);
    }

    @Test
    @DisplayName("不存在的 key 或空输入应返回 false，不抛异常")
    void 无效输入应返回false() {
        assertFalse(captchaService.verify("not-exist-key", "ABCD"));
        assertFalse(captchaService.verify(null, "ABCD"));
        assertFalse(captchaService.verify("key", null));
        assertFalse(captchaService.verify("", ""));
        assertFalse(captchaService.verify("key", "   "));
    }

    @Test
    @DisplayName("TTL 应为 120 秒")
    void TTL应正确() {
        CaptchaService.CaptchaResult result = captchaService.generate();

        Long ttl = redis.getExpire("auth:captcha:" + result.captchaKey());
        assertTrue(ttl != null && ttl > 0 && ttl <= 120,
                "TTL 应接近 120 秒，实际：" + ttl);

        // 清理
        redis.delete("auth:captcha:" + result.captchaKey());
    }

    @Test
    @DisplayName("HTTP 接口无需 token 即可访问")
    void 接口应放行() throws Exception {
        mockMvc.perform(get("/auth/captcha"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.captchaKey").isNotEmpty())
                .andExpect(jsonPath("$.data.imageBase64").isNotEmpty());
    }

    @Test
    @DisplayName("每次生成的 key 都不同")
    void key应每次不同() {
        String k1 = captchaService.generate().captchaKey();
        String k2 = captchaService.generate().captchaKey();

        assertNotEquals(k1, k2, "key 重复会导致验证码互相覆盖");

        redis.delete("auth:captcha:" + k1);
        redis.delete("auth:captcha:" + k2);
    }
}
