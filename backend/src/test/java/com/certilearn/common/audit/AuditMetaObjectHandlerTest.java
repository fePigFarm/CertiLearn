package com.certilearn.common.audit;

import com.certilearn.exam.entity.ExamProject;
import com.certilearn.exam.mapper.ExamProjectMapper;
import com.certilearn.security.JwtAuthentication;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 审计字段自动填充的验证。
 *
 * <h3>验证什么</h3>
 * <ol>
 *   <li>登录状态下 insert → {@code createdBy} 和 {@code updatedBy} 都被填上</li>
 *   <li>登录状态下 update → 只更新 {@code updatedBy}，{@code createdBy} 保持不变</li>
 *   <li>未登录状态下 insert → 两个字段都是 {@code null}，不抛异常</li>
 * </ol>
 *
 * <h3>为什么手动设置 SecurityContext 而不是走 HTTP</h3>
 * <p>本测试只关心「{@link AuditMetaObjectHandler} 能否从 {@code SecurityContext}
 * 取到用户」，与 HTTP 层无关。直接设置上下文更直接，也更快。</p>
 *
 * <p>完整的 HTTP 链路（带 token → 过滤器 → SecurityContext）由
 * {@code JwtAuthenticationFilterTest} 覆盖。</p>
 */
@SpringBootTest
@Transactional
class AuditMetaObjectHandlerTest {

    @Autowired
    private ExamProjectMapper examProjectMapper;

    /** 测试用的用户ID */
    private static final Long TEST_USER_ID = 888L;

    @AfterEach
    void cleanup() {
        // 清空 SecurityContext，避免影响其他测试
        SecurityContextHolder.clearContext();
    }

    /** 模拟「已登录」状态 */
    private void loginAs(Long userId) {
        JwtAuthentication auth = new JwtAuthentication(
                userId, "test-jti", List.of("exam:project:add"));
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    /** 构造一个待插入的项目 */
    private ExamProject newProject(String name) {
        ExamProject project = new ExamProject();
        project.setName(name);
        project.setCode("AUDIT-" + UUID.randomUUID().toString().substring(0, 8));
        project.setSort(0);
        project.setStatus("ENABLED");
        // 注意：不设置 createdBy / updatedBy，让处理器自动填
        return project;
    }

    @Test
    @DisplayName("登录状态下 insert 应自动填充 createdBy 和 updatedBy")
    void 插入应自动填充审计字段() {
        loginAs(TEST_USER_ID);

        ExamProject project = newProject("审计测试项目");
        examProjectMapper.insert(project);

        // 插入后实体对象上的字段应已被填充（处理器是反射写入的）
        assertNotNull(project.getId(), "ID 应由雪花算法生成");
        assertEquals(TEST_USER_ID, project.getCreatedBy(), "createdBy 应被自动填充");
        assertEquals(TEST_USER_ID, project.getUpdatedBy(), "updatedBy 应被自动填充");

        // 从数据库再查一次，确认真的写进去了
        ExamProject saved = examProjectMapper.selectById(project.getId());
        assertEquals(TEST_USER_ID, saved.getCreatedBy(), "数据库中的 createdBy 应正确");
        assertEquals(TEST_USER_ID, saved.getUpdatedBy(), "数据库中的 updatedBy 应正确");
    }

    @Test
    @DisplayName("登录状态下 update 应只更新 updatedBy，createdBy 保持不变")
    void 更新应只改updatedBy() {
        // ① 用用户 888 创建
        loginAs(TEST_USER_ID);
        ExamProject project = newProject("审计测试-更新");
        examProjectMapper.insert(project);
        Long projectId = project.getId();
        assertEquals(TEST_USER_ID, project.getCreatedBy());

        // ② 换成用户 999 来更新
        Long anotherUserId = 999L;
        loginAs(anotherUserId);

        ExamProject update = new ExamProject();
        update.setId(projectId);
        update.setName("审计测试-更新后");
        examProjectMapper.updateById(update);

        // ③ 验证：createdBy 还是 888，updatedBy 变成 999
        ExamProject saved = examProjectMapper.selectById(projectId);
        assertEquals(TEST_USER_ID, saved.getCreatedBy(),
                "createdBy 应保持创建时的值，不被更新覆盖");
        assertEquals(anotherUserId, saved.getUpdatedBy(),
                "updatedBy 应变成最后修改人");
    }

    @Test
    @DisplayName("未登录状态下 insert 应留 null，不抛异常")
    void 未登录插入应留空() {
        // 不设置 SecurityContext，模拟定时任务 / 初始化脚本
        SecurityContextHolder.clearContext();

        ExamProject project = newProject("审计测试-未登录");
        examProjectMapper.insert(project);

        // 不抛异常，字段留空
        assertNotNull(project.getId(), "插入本身应成功");
        assertNull(project.getCreatedBy(), "未登录时 createdBy 应为 null");
        assertNull(project.getUpdatedBy(), "未登录时 updatedBy 应为 null");

        ExamProject saved = examProjectMapper.selectById(project.getId());
        assertNull(saved.getCreatedBy());
    }

    @Test
    @DisplayName("显式设置了 createdBy 时，处理器不应覆盖")
    void 显式值不应被覆盖() {
        loginAs(TEST_USER_ID);

        ExamProject project = newProject("审计测试-显式值");
        // 手动指定一个不同的创建人
        project.setCreatedBy(777L);
        project.setUpdatedBy(777L);

        examProjectMapper.insert(project);

        // strictInsertFill 只在字段为 null 时才填充，显式值应保留
        assertEquals(777L, project.getCreatedBy(), "显式设置的 createdBy 不应被覆盖");
    }
}
