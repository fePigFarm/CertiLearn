package com.certilearn.security;

import com.certilearn.common.config.JwtProperties;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;

/**
 * 登录会话的 Redis 存取。
 *
 * <h3>数据结构</h3>
 * <pre>
 * key   = auth:session:{userId}          例：auth:session:1
 * value = {"jti":"30bf...","permissions":["exam:project:add", ...]}
 * TTL   = 与 JWT 有效期一致（默认 2 小时）
 * </pre>
 *
 * <h3>为什么 key 用 userId 而不是 jti</h3>
 * <p>用 jti 时，同一用户多次登录会产生多个 key。要「禁用账号立即失效」，
 * 就得先找出该用户的所有 jti 再逐个删除，或者扫描全库（生产环境禁止）。</p>
 * <p>用 userId 则一个用户只有一条会话，{@code DEL} 一条命令就能全端下线。
 * 代价是后登录会顶掉先登录——对后台管理系统这是期望行为。</p>
 *
 * <h3>为什么用 StringRedisTemplate 而不是默认的 RedisTemplate</h3>
 * <p>默认 {@code RedisTemplate} 使用 JDK 序列化，key 会变成带二进制前缀的乱码，
 * 用 {@code redis-cli} 完全没法读。这里 key 存纯字符串、value 存 JSON，
 * 排查问题时能直接用 {@code GET auth:session:1} 看到内容。</p>
 *
 * <h3>为什么 TTL 必须设置</h3>
 * <p>Redis 不会自动清理不过期的 key。不设 TTL 的话，用户登出后会话会永久残留，
 * 内存持续增长。TTL 与 JWT 的 {@code exp} 对齐：token 过期后会话也没有存在意义。</p>
 */
@Component
public class SessionStore {

    private static final Logger log = LoggerFactory.getLogger(SessionStore.class);

    /** key 前缀。Redis 是共享的，加前缀避免与其他业务冲突，也便于按前缀排查 */
    private static final String KEY_PREFIX = "auth:session:";

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final JwtProperties jwtProperties;

    public SessionStore(StringRedisTemplate redis,
                        ObjectMapper objectMapper,
                        JwtProperties jwtProperties) {
        this.redis = redis;
        this.objectMapper = objectMapper;
        this.jwtProperties = jwtProperties;
    }

    /**
     * 保存会话，TTL 与 JWT 有效期一致。
     *
     * <p>同一用户重复登录时覆盖旧会话，旧 token 的 jti 随即不匹配，实现「顶替下线」。</p>
     *
     * @param userId  用户ID
     * @param session 会话内容
     */
    public void save(Long userId, LoginSession session) {
        String key = key(userId);
        try {
            String json = objectMapper.writeValueAsString(session);
            redis.opsForValue().set(key, json, Duration.ofSeconds(jwtProperties.expireSeconds()));
        } catch (JsonProcessingException e) {
            // 序列化失败属于编程错误（字段无法转 JSON），不应静默
            throw new IllegalStateException("会话序列化失败 userId=" + userId, e);
        }
    }

    /**
     * 读取会话。
     *
     * <p><b>Redis 异常时不吞掉</b>：调用方（过滤器）需要区分「没有会话」和
     * 「Redis 挂了」。前者返回 401，后者也应拒绝请求（fail-closed），
     * 绝不能因为存储故障就放行所有请求。</p>
     *
     * @param userId 用户ID
     * @return 会话；不存在或已过期时返回 {@link Optional#empty()}
     */
    public Optional<LoginSession> find(Long userId) {
        String json = redis.opsForValue().get(key(userId));
        if (json == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(objectMapper.readValue(json, LoginSession.class));
        } catch (JsonProcessingException e) {
            // 数据结构变更或写入脏数据。当作无效会话处理，同时记录以便排查
            log.warn("会话反序列化失败，按无效会话处理 userId={} json={}", userId, json, e);
            return Optional.empty();
        }
    }

    /**
     * 删除会话。用于登出、禁用账号、改权限后强制刷新。
     *
     * @param userId 用户ID
     */
    public void delete(Long userId) {
        redis.delete(key(userId));
    }

    /**
     * 判断会话是否存在。比 {@link #find} 轻量，不需要反序列化。
     *
     * @param userId 用户ID
     * @return true 表示存在有效会话
     */
    public boolean exists(Long userId) {
        return Boolean.TRUE.equals(redis.hasKey(key(userId)));
    }

    /** 构造 Redis key。集中在一处，避免各处手拼前缀拼错 */
    private String key(Long userId) {
        return KEY_PREFIX + userId;
    }
}
