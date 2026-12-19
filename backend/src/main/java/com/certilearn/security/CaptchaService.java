package com.certilearn.security;

import com.certilearn.common.config.CaptchaProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.UUID;

/**
 * 图形验证码服务。
 *
 * <h3>为什么需要验证码</h3>
 * <p>注册、登录这类<b>公开接口</b>没有认证保护，任何人都能调用。
 * 没有验证码时，脚本可以每秒请求上千次，导致批量注册、撞库。
 * 验证码的作用是「证明调用方是人」，让脚本失效。</p>
 *
 * <h3>为什么用 uuid 作为 key 而不是存在 Session 里</h3>
 * <p>本项目是 {@code STATELESS}（不创建 HttpSession）。前端拿到 uuid 后，
 * 提交表单时一并回传，后端据此从 Redis 取出答案比对。整个过程无状态。</p>
 *
 * <h3>三个安全要点</h3>
 * <ul>
 *   <li><b>校验后立即删除</b>：否则同一验证码可重复使用，等于没有验证码</li>
 *   <li><b>比对不区分大小写</b>：用户输入 {@code 7k3m} 与 {@code 7K3M} 等价，
 *       安全性没有损失（可能性空间不变），但体验明显更好</li>
 *   <li><b>排除易混淆字符</b>：{@code 0/O}、{@code 1/I/l} 会让用户反复输错</li>
 * </ul>
 *
 * <h3>为什么不用第三方库</h3>
 * <p>{@code java.awt} 是 JDK 自带，足够画出带干扰的验证码。
 * 引入 kaptcha / hutool 只为这一件事，收益不足以抵消依赖成本。
 * 注意：无头服务器需要设置 {@code -Djava.awt.headless=true}（Spring Boot 默认已设）。</p>
 */
@Service
public class CaptchaService {

    private static final Logger log = LoggerFactory.getLogger(CaptchaService.class);

    /** Redis key 前缀。与 auth:session: 并列，便于按 auth:* 统一排查 */
    private static final String KEY_PREFIX = "auth:captcha:";

    /**
     * 字符集：去掉易混淆的 0/O/o、1/I/l。
     *
     * <p>去掉后剩 30 个字符，4 位共 30^4 = 81 万种组合。
     * 配合 2 分钟有效期和一次性使用，脚本无法有效爆破。</p>
     */
    private static final char[] CHARS = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ".toCharArray();

    /**
     * 用 SecureRandom 而不是 Random：Random 的种子可预测，
     * 攻击者可能推算出后续生成的验证码。
     */
    private static final SecureRandom RANDOM = new SecureRandom();

    private final StringRedisTemplate redis;
    private final CaptchaProperties properties;

    public CaptchaService(StringRedisTemplate redis, CaptchaProperties properties) {
        this.redis = redis;
        this.properties = properties;
    }

    /**
     * 生成验证码。
     *
     * @return 验证码 key（前端需回传）与图片的 base64 编码
     */
    public CaptchaResult generate() {
        String code = randomCode();
        String captchaKey = UUID.randomUUID().toString().replace("-", "");

        // 存答案。TTL 到期自动清理，无需手动维护
        redis.opsForValue().set(KEY_PREFIX + captchaKey, code,
                Duration.ofSeconds(properties.expireSeconds()));

        String imageBase64 = renderBase64(code);
        log.debug("生成验证码 key={} code={}", captchaKey, code);

        return new CaptchaResult(captchaKey, imageBase64);
    }

    /**
     * 校验验证码。
     *
     * <p><b>无论成功失败都会删除 Redis 中的记录</b>：成功后删除防止重放，
     * 失败后删除防止暴力尝试同一个 key（否则攻击者可以在有效期内反复猜）。</p>
     *
     * @param captchaKey  前端回传的 key
     * @param input       用户输入的字符
     * @return true 表示校验通过
     */
    public boolean verify(String captchaKey, String input) {
        if (captchaKey == null || captchaKey.isBlank() || input == null || input.isBlank()) {
            return false;
        }

        String redisKey = KEY_PREFIX + captchaKey;
        String expected = redis.opsForValue().get(redisKey);

        // 一次性：读到就删，无论对错
        redis.delete(redisKey);

        if (expected == null) {
            // 已过期或从未生成
            return false;
        }
        return expected.equalsIgnoreCase(input.trim());
    }

    /** 生成随机字符序列 */
    private String randomCode() {
        StringBuilder sb = new StringBuilder(properties.length());
        for (int i = 0; i < properties.length(); i++) {
            sb.append(CHARS[RANDOM.nextInt(CHARS.length)]);
        }
        return sb.toString();
    }

    /**
     * 把验证码画成图片并 base64 编码。
     *
     * <p>干扰元素的作用是增加 OCR 识别难度：</p>
     * <ul>
     *   <li>噪点：随机彩色小点</li>
     *   <li>干扰线：穿过文字的曲线</li>
     *   <li>字符随机旋转与颜色：避免固定模板被匹配</li>
     * </ul>
     *
     * @param code 验证码字符
     * @return 不含 data URI 前缀的 base64 字符串
     */
    private String renderBase64(String code) {
        int width = properties.width();
        int height = properties.height();

        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();

        try {
            // 抗锯齿，否则文字边缘有明显锯齿
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            // 背景：浅色，保证与文字有足够对比度
            g.setColor(new Color(245, 247, 250));
            g.fillRect(0, 0, width, height);

            // 噪点
            for (int i = 0; i < 80; i++) {
                g.setColor(randomColor(150, 220));
                g.fillOval(RANDOM.nextInt(width), RANDOM.nextInt(height), 2, 2);
            }

            // 干扰线
            for (int i = 0; i < 4; i++) {
                g.setColor(randomColor(120, 200));
                g.drawLine(RANDOM.nextInt(width), RANDOM.nextInt(height),
                        RANDOM.nextInt(width), RANDOM.nextInt(height));
            }

            // 文字：逐字符绘制，每个字符独立旋转
            int charWidth = width / (properties.length() + 1);
            int fontSize = (int) (height * 0.65);
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, fontSize));

            for (int i = 0; i < code.length(); i++) {
                // 深色，与浅色背景对比
                g.setColor(randomColor(20, 110));

                double angle = (RANDOM.nextDouble() - 0.5) * 0.5;  // ±0.25 弧度
                int x = charWidth / 2 + i * charWidth;
                int y = height / 2 + fontSize / 3;

                g.rotate(angle, x, y);
                g.drawString(String.valueOf(code.charAt(i)), x, y);
                g.rotate(-angle, x, y);   // 复位，避免影响下一个字符
            }
        } finally {
            // Graphics2D 持有本地资源，必须释放
            g.dispose();
        }

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(image, "PNG", out);
            return Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (IOException e) {
            // 写内存流不会失败，属于编程错误
            throw new IllegalStateException("验证码图片生成失败", e);
        }
    }

    /** 生成指定区间的随机颜色，用于控制明暗 */
    private Color randomColor(int min, int max) {
        int range = max - min;
        return new Color(
                min + RANDOM.nextInt(range),
                min + RANDOM.nextInt(range),
                min + RANDOM.nextInt(range));
    }

    /**
     * 验证码生成结果。
     *
     * @param captchaKey  Redis 中的 key（前端需回传，服务端据此查答案）
     * @param imageBase64 图片的 base64 编码，前端可直接用于
     *                    {@code <img src="data:image/png;base64,...">}
     */
    public record CaptchaResult(String captchaKey, String imageBase64) {
    }
}
