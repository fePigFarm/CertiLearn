package com.certilearn.system.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.certilearn.system.entity.SysUser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 种子管理员账号（{@code docs/database/sql/seed_admin_user.sql}）的可用性验证。
 *
 * <p>这个测试回答一个具体问题：<b>数据库里那个手写的 BCrypt 哈希，
 * 读出来之后能不能真的校验通过？</b></p>
 *
 * <p>不能只靠"哈希是我生成的"来相信它，因为中间有好几个环节可能出错：</p>
 * <ul>
 *   <li>SQL 里的 {@code $} 符号被 shell 展开或客户端转义</li>
 *   <li>哈希被复制时漏字符、混入空格或换行</li>
 *   <li>列长度不够导致截断（MySQL 非严格模式下静默发生）</li>
 * </ul>
 * <p>任何一条发生，症状都是"密码正确但永远登录失败"，且极难定位。
 * 这个测试把整条链路拉通验一遍。</p>
 */
@SpringBootTest
class SeedAdminUserTest {

    @Autowired
    private SysUserMapper sysUserMapper;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    @DisplayName("种子 admin 账号应能查到、状态正常、密码校验通过")
    void 种子管理员账号应可登录() {
        SysUser user = sysUserMapper.selectOne(
                new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, "admin"));

        assertNotNull(user, "未找到 admin 账号，请先执行 docs/database/sql/seed_admin_user.sql");

        // ① 状态必须是启用，否则登录逻辑会直接拒绝
        assertEquals("ENABLED", user.getStatus(), "admin 账号状态应为 ENABLED");

        // ② 哈希必须是完整的 60 字符。
        //    如果 SQL 里的 $ 被 shell 展开，长度会变短；如果列长度不够，会被截断。
        //    这两种情况都会让下面第 ③ 步失败，但先断言长度能更快定位原因。
        String hash = user.getPasswordHash();
        assertNotNull(hash);
        assertEquals(60, hash.length(),
                "BCrypt 哈希应为 60 字符，实际 " + hash.length() + "，可能被截断或转义：[" + hash + "]");

        // ③ 最关键的一条：从库里读出来的哈希，必须能被 BCrypt 校验通过
        assertTrue(passwordEncoder.matches("Admin@123456", hash),
                "种子账号的密码哈希无法校验通过，登录必然失败");

        // ④ 反向验证：错误密码必须被拒绝，否则等于没有校验
        assertFalse(passwordEncoder.matches("Admin@123457", hash),
                "错误密码竟然校验通过了，说明哈希比对逻辑有问题");
    }
}
