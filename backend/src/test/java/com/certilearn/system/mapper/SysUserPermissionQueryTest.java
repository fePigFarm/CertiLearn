package com.certilearn.system.mapper;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link SysUserMapper#selectPermissionCodesByUserId(Long)} 的五表联查验证。
 *
 * <p>这个测试回答一个问题：<b>从 userId 能不能正确查出权限码列表？</b></p>
 *
 * <p>依赖 {@code docs/database/sql/seed_rbac.sql} 已执行
 * （admin 账号 id=1，拥有 20 个权限码）。</p>
 */
@SpringBootTest
class SysUserPermissionQueryTest {

    @Autowired
    private SysUserMapper sysUserMapper;

    @Test
    @DisplayName("admin 用户应查出 20 个权限码")
    void 应查出全部权限码() {
        List<String> codes = sysUserMapper.selectPermissionCodesByUserId(1L);

        assertNotNull(codes, "不应返回 null，无权限时应返回空列表");
        assertEquals(29, codes.size(), "admin 应拥有 29 个权限码，实际：" + codes);

        // 抽查几个关键权限码，确认内容正确而不只是数量对
        assertTrue(codes.contains("exam:project:add"), "缺少新增考试项目权限");
        assertTrue(codes.contains("exam:project:delete"), "缺少删除考试项目权限");
        assertTrue(codes.contains("exam:specialty:update"), "缺少修改专业方向权限");
    }

    @Test
    @DisplayName("不存在的用户应返回空列表，而不是 null")
    void 不存在的用户应返回空列表() {
        List<String> codes = sysUserMapper.selectPermissionCodesByUserId(999999L);

        assertNotNull(codes, "MyBatis 查无结果时返回空列表，不应为 null");
        assertTrue(codes.isEmpty(), "不存在的用户不应有任何权限，实际：" + codes);
    }

    @Test
    @DisplayName("权限码格式应为「模块:资源:动作」三段式")
    void 权限码格式应正确() {
        List<String> codes = sysUserMapper.selectPermissionCodesByUserId(1L);

        for (String code : codes) {
            String[] parts = code.split(":");
            assertEquals(3, parts.length,
                    "权限码应为三段式，实际：" + code);
            assertFalse(parts[0].isEmpty() || parts[1].isEmpty() || parts[2].isEmpty(),
                    "权限码各段不应为空：" + code);
        }
    }
}
