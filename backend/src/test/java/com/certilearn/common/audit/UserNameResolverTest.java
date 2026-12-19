package com.certilearn.common.audit;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link UserNameResolver} 的验证。
 */
@SpringBootTest
@Transactional
class UserNameResolverTest {

    @Autowired
    private UserNameResolver resolver;

    /** 种子数据里 admin 的ID */
    private static final Long ADMIN_ID = 1L;

    @Test
    @DisplayName("按ID应查出昵称")
    void 应查出昵称() {
        Map<Long, String> result = resolver.resolve(List.of(ADMIN_ID));

        assertEquals(1, result.size());
        assertEquals("超级管理员", result.get(ADMIN_ID), "应返回昵称而不是账号");
    }

    @Test
    @DisplayName("空集合应返回空 Map，不查库")
    void 空集合应返回空() {
        assertTrue(resolver.resolve(List.of()).isEmpty());
        assertTrue(resolver.resolve(null).isEmpty());
    }

    @Test
    @DisplayName("含 null 的集合应过滤掉 null，不影响其他ID")
    void 应过滤null() {
        // 模拟列表页：有些记录的 createdBy 是 null（旧数据）
        Map<Long, String> result = resolver.resolve(
                java.util.Arrays.asList(ADMIN_ID, null, null));

        assertEquals(1, result.size(), "null 应被过滤，只查出 admin");
        assertNotNull(result.get(ADMIN_ID));
    }

    @Test
    @DisplayName("重复ID应去重，结果只有一条")
    void 重复ID应去重() {
        // 模拟：10 条记录都是 admin 创建的
        Map<Long, String> result = resolver.resolve(
                List.of(ADMIN_ID, ADMIN_ID, ADMIN_ID));

        assertEquals(1, result.size(), "重复ID应去重");
    }

    @Test
    @DisplayName("不存在的ID应不出现在结果中")
    void 不存在的ID应缺失() {
        Map<Long, String> result = resolver.resolve(List.of(ADMIN_ID, 999999L));

        assertEquals(1, result.size(), "只应返回存在的用户");
        assertNotNull(result.get(ADMIN_ID));
        assertFalse(result.containsKey(999999L), "不存在的ID不应出现");
    }

    @Test
    @DisplayName("resolveBoth 应合并两批ID并去重")
    void resolveBoth应合并() {
        // 同一用户既是创建人又是更新人
        Map<Long, String> result = resolver.resolveBoth(
                List.of(ADMIN_ID), List.of(ADMIN_ID));

        assertEquals(1, result.size(), "两批合并后应去重");
        assertEquals("超级管理员", result.get(ADMIN_ID));
    }

    @Test
    @DisplayName("resolveBoth 允许某一批为 null")
    void resolveBoth允许null() {
        Map<Long, String> result = resolver.resolveBoth(List.of(ADMIN_ID), null);
        assertEquals(1, result.size());

        result = resolver.resolveBoth(null, List.of(ADMIN_ID));
        assertEquals(1, result.size());

        result = resolver.resolveBoth(null, null);
        assertTrue(result.isEmpty());
    }
}
