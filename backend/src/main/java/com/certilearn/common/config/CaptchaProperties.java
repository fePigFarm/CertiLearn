package com.certilearn.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 图形验证码配置，绑定 {@code certilearn.security.captcha.*}。
 *
 * @param expireSeconds 有效期（秒）
 * @param length        字符数
 * @param width         图片宽度（像素）
 * @param height        图片高度（像素）
 */
@ConfigurationProperties(prefix = "certilearn.security.captcha")
public record CaptchaProperties(
        int expireSeconds,
        int length,
        int width,
        int height
) {
}
