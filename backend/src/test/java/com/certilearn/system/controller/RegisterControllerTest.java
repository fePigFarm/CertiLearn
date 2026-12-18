package com.certilearn.system.controller;

import com.certilearn.common.result.ResultCode;
import com.certilearn.security.CaptchaService;
import com.certilearn.system.dto.RegisterDTO;
import com.certilearn.system.entity.SysUser;
import com.certilearn.system.mapper.SysUserMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 注册接口的验证。
 *
 * <p>验证：正常注册、密码正确哈希、验证码错误被拒、用户名重复被拒、
 * 参数校验、注册后无权限。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RegisterControllerTest {

    private static final String REGISTER_URL = "/auth/register";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CaptchaService captchaService;

    @Autowired
    private StringRedisTemplate redis;

    @Autowired
    private SysUserMapper sysUserMapper;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String createdUsername;

    @AfterEach
    void cleanup() {
        if (createdUsername != null) {
            SysUser user = sysUserMapper.selectOne(
                    new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, createdUsername));
            if (user != null) {
                // 物理删除，避免逻辑删除后 uk_username 仍被占用影响后续测试
                sysUserMapper.deleteById(user.getId());
            }
        }
    }

    /**
     * 生成验证码并返回 {captchaKey, code}。
     *
     * <p>从 Redis 直接读答案——测试专用，生产代码不该这样。</p>
     */
    private String[] generateCaptcha() {
        CaptchaService.CaptchaResult result = captchaService.generate();
        String code = redis.opsForValue().get("auth:captcha:" + result.captchaKey());
        return new String[]{result.captchaKey(), code};
    }

    private String randomUsername() {
        return "reg" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    }

    @Test
    @DisplayName("正常注册：返回成功，密码以 BCrypt 哈希存储，且无法用明文直接比对")
    void 正常注册应成功() throws Exception {
        String[] captcha = generateCaptcha();
        createdUsername = randomUsername();

        RegisterDTO dto = new RegisterDTO();
        dto.setUsername(createdUsername);
        dto.setPassword("MyPassword123");
        dto.setNickname("测试用户");
        dto.setCaptchaKey(captcha[0]);
        dto.setCaptchaCode(captcha[1]);

        mockMvc.perform(post(REGISTER_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                // 不返回 token
                .andExpect(jsonPath("$.data").doesNotExist());

        // 数据库应有这条记录
        SysUser saved = sysUserMapper.selectOne(
                new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, createdUsername));
        assertNotNull(saved, "注册后数据库应有该用户");

        // 密码必须是 BCrypt 哈希，不是明文
        assertNotEquals("MyPassword123", saved.getPasswordHash(), "密码不能明文存储");
        assertEquals(60, saved.getPasswordHash().length(), "BCrypt 哈希应为 60 字符");
        assertTrue(passwordEncoder.matches("MyPassword123", saved.getPasswordHash()),
                "哈希应能校验通过");

        // 状态应为启用
        assertEquals("ENABLED", saved.getStatus());

        // 不应自动分配角色
        Integer roleCount = sysUserMapper.selectPermissionCodesByUserId(saved.getId()).size();
        assertEquals(0, roleCount, "新注册用户不应有任何权限");
    }

    @Test
    @DisplayName("验证码错误应返回 400，且不创建用户")
    void 验证码错误应拒绝() throws Exception {
        String[] captcha = generateCaptcha();
        createdUsername = randomUsername();

        RegisterDTO dto = new RegisterDTO();
        dto.setUsername(createdUsername);
        dto.setPassword("MyPassword123");
        dto.setCaptchaKey(captcha[0]);
        dto.setCaptchaCode("WRONG");   // 故意错

        mockMvc.perform(post(REGISTER_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(ResultCode.BAD_REQUEST.getCode()));

        // 用户不应被创建
        assertNull(sysUserMapper.selectOne(
                        new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, createdUsername)),
                "验证码错误时不应创建用户");
    }

    @Test
    @DisplayName("验证码一次性：同一 key 不能用第二次")
    void 验证码不可重用() throws Exception {
        String[] captcha = generateCaptcha();
        createdUsername = randomUsername();

        RegisterDTO dto = new RegisterDTO();
        dto.setUsername(createdUsername);
        dto.setPassword("MyPassword123");
        dto.setCaptchaKey(captcha[0]);
        dto.setCaptchaCode(captcha[1]);

        // 第一次成功
        mockMvc.perform(post(REGISTER_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(dto)))
                .andExpect(jsonPath("$.code").value(200));

        // 用同一个验证码再注册另一个账号
        String anotherUsername = randomUsername();
        dto.setUsername(anotherUsername);

        mockMvc.perform(post(REGISTER_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(dto)))
                .andExpect(jsonPath("$.code").value(ResultCode.BAD_REQUEST.getCode()));

        assertNull(sysUserMapper.selectOne(
                new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, anotherUsername)));
    }

    @Test
    @DisplayName("用户名重复应返回 409")
    void 用户名重复应返回409() throws Exception {
        String[] captcha = generateCaptcha();

        RegisterDTO dto = new RegisterDTO();
        dto.setUsername("admin");   // 种子数据里已存在
        dto.setPassword("MyPassword123");
        dto.setCaptchaKey(captcha[0]);
        dto.setCaptchaCode(captcha[1]);

        mockMvc.perform(post(REGISTER_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(ResultCode.CONFLICT.getCode()));
    }

    @Test
    @DisplayName("密码过短应返回 400")
    void 密码过短应返回400() throws Exception {
        String[] captcha = generateCaptcha();
        createdUsername = randomUsername();

        RegisterDTO dto = new RegisterDTO();
        dto.setUsername(createdUsername);
        dto.setPassword("1234567");   // 7 位，少于 8
        dto.setCaptchaKey(captcha[0]);
        dto.setCaptchaCode(captcha[1]);

        mockMvc.perform(post(REGISTER_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(ResultCode.BAD_REQUEST.getCode()));
    }

    @Test
    @DisplayName("用户名含非法字符应返回 400")
    void 用户名非法字符应返回400() throws Exception {
        String[] captcha = generateCaptcha();

        RegisterDTO dto = new RegisterDTO();
        dto.setUsername("bad user!");   // 含空格和感叹号
        dto.setPassword("MyPassword123");
        dto.setCaptchaKey(captcha[0]);
        dto.setCaptchaCode(captcha[1]);

        mockMvc.perform(post(REGISTER_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(ResultCode.BAD_REQUEST.getCode()));
    }

    @Test
    @DisplayName("注册接口无需 token 即可访问")
    void 接口应放行() throws Exception {
        String[] captcha = generateCaptcha();
        createdUsername = randomUsername();

        RegisterDTO dto = new RegisterDTO();
        dto.setUsername(createdUsername);
        dto.setPassword("MyPassword123");
        dto.setCaptchaKey(captcha[0]);
        dto.setCaptchaCode(captcha[1]);

        // 不带 Authorization 头，应能成功
        mockMvc.perform(post(REGISTER_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(dto)))
                .andExpect(jsonPath("$.code").value(200));
    }
}
