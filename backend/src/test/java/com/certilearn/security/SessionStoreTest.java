package com.certilearn.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link SessionStore} 的行为验证。
 *
 * <p>验证四件事：存取一致、覆盖生效（顶替）、删除生效、TTL 正确设置。</p>
 *
 * <p>使用固定的测试 userId（999999）避免污染真实数据，
 * 每个用例结束后清理。</p>
 */
@SpringBootTest
class SessionStoreTest {

    /** 测试专用 userId，不会与真实数据冲突（真实用户 id 是雪花 ID 或种子数据 1） */
    private static final Long TEST_USER_ID = 999999L;

    @Autowired
    private SessionStore sessionStore;

    @Autowired
    private StringRedisTemplate redis;

    @AfterEach
    void cleanup() {
        sessionStore.delete(TEST_USER_ID);
    }

    @Test
    @DisplayName("保存后应能原样读回")
    void 保存后应能读回() {
        LoginSession session = new LoginSession("jti-aaa", List.of("exam:project:add", "exam:project:view"));

        sessionStore.save(TEST_USER_ID, session);
        Optional<LoginSession> found = sessionStore.find(TEST_USER_ID);

        assertTrue(found.isPresent(), "保存后应立即能读到");
        assertEquals("jti-aaa", found.get().jti());
        assertEquals(List.of("exam:project:add", "exam:project:view"), found.get().permissions());
    }

    @Test
    @DisplayName("重复登录应覆盖旧会话，旧 jti 随即失效")
    void 重复登录应覆盖旧会话() {
        // 第一次登录
        sessionStore.save(TEST_USER_ID, new LoginSession("jti-old", List.of("exam:project:view")));

        // 第二次登录，jti 变了
        sessionStore.save(TEST_USER_ID, new LoginSession("jti-new", List.of("exam:project:add")));

        LoginSession current = sessionStore.find(TEST_USER_ID).orElseThrow();

        // 只剩最新会话
        assertEquals("jti-new", current.jti(), "应保留最新会话");
        assertFalse(current.matchesJti("jti-old"), "旧 jti 应不再匹配（被顶下线）");
        assertTrue(current.matchesJti("jti-new"), "新 jti 应匹配");
    }

    @Test
    @DisplayName("删除后应查不到")
    void 删除后应查不到() {
        sessionStore.save(TEST_USER_ID, new LoginSession("jti-xxx", List.of()));
        assertTrue(sessionStore.exists(TEST_USER_ID));

        sessionStore.delete(TEST_USER_ID);

        assertFalse(sessionStore.exists(TEST_USER_ID), "删除后不应存在");
        assertTrue(sessionStore.find(TEST_USER_ID).isEmpty(), "删除后应返回 empty");
    }

    @Test
    @DisplayName("TTL 应与 JWT 有效期一致")
    void TTL应与JWT有效期一致() {
        sessionStore.save(TEST_USER_ID, new LoginSession("jti-ttl", List.of()));

        Long ttl = redis.getExpire("auth:session:" + TEST_USER_ID);
        assertTrue(ttl != null && ttl > 0, "必须设置 TTL，否则会话永久残留，实际：" + ttl);

        // 默认配置是 7200 秒，允许少量误差（执行耗时）
        assertTrue(ttl <= 7200 && ttl > 7100,
                "TTL 应接近 7200 秒（JWT 有效期），实际：" + ttl);
    }

    @Test
    @DisplayName("key 应为 auth:session:{userId} 格式，且 value 是可直接阅读的 JSON")
    void key和value格式应可读() {
        sessionStore.save(TEST_USER_ID, new LoginSession("jti-fmt", List.of("exam:project:add")));

        // key 是纯字符串，不是 JDK 序列化的二进制
        assertTrue(Boolean.TRUE.equals(redis.hasKey("auth:session:" + TEST_USER_ID)),
                "key 应为纯字符串 auth:session:{userId}");

        // value 是 JSON，redis-cli 里能直接看懂
        String raw = redis.opsForValue().get("auth:session:" + TEST_USER_ID);
        assertTrue(raw != null && raw.startsWith("{"), "value 应为 JSON 对象，实际：" + raw);
        assertTrue(raw.contains("\"jti\""), "JSON 应含 jti 字段，实际：" + raw);
        assertTrue(raw.contains("\"permissions\""), "JSON 应含 permissions 字段，实际：" + raw);
    }

    @Test
    @DisplayName("不存在的会话应返回 empty 而不是抛异常")
    void 不存在的会话应返回empty() {
        sessionStore.delete(TEST_USER_ID);

        assertTrue(sessionStore.find(TEST_USER_ID).isEmpty());
        assertFalse(sessionStore.exists(TEST_USER_ID));
    }
}
