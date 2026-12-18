package com.certilearn.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * JWT 相关配置，绑定 {@code application.yml} 中的 {@code certilearn.security.jwt.*}。
 *
 * <p>为什么用 {@code @ConfigurationProperties} 而不是 {@code @Value}：</p>
 * <ul>
 *   <li>多个相关配置项聚在一个类里，改起来集中</li>
 *   <li>类型安全：{@code expireSeconds} 直接是 {@code long}，不用手动转</li>
 *   <li>支持 IDE 提示和校验（配合 {@code spring-boot-configuration-processor}）</li>
 * </ul>
 *
 * <p><b>密钥不能硬编码在代码里。</b>这里通过 {@code ${ENV:default}} 语法支持环境变量覆盖，
 * 生产环境必须注入 {@code CERTILEARN_JWT_SECRET}，否则用默认值等于没有防护。</p>
 *
 * @param secret        签名密钥，HS256 要求至少 32 字节
 * @param expireSeconds token 有效期（秒）
 * @param issuer        签发方标识，写入 {@code iss} 声明
 */
@ConfigurationProperties(prefix = "certilearn.security.jwt")
public record JwtProperties(
        String secret,
        long expireSeconds,
        String issuer
) {
}
