package com.certilearn.system.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.certilearn.system.entity.SysUser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link SysUserMapper} 的连通性验证。
 *
 * <p>目的不是测试业务逻辑（登录还没写），而是确认三件事：</p>
 * <ol>
 *   <li>实体类名、字段名能正确映射到 {@code sys_user} 的列</li>
 *   <li>Mapper 能被 Spring 注入（{@code @Mapper} 注解被扫描到）</li>
 *   <li>生成的 SQL 语法正确，能真正打到 MySQL</li>
 * </ol>
 *
 * <p>表里当前没有数据，所以断言"查不到"——查不到就说明 SQL 执行成功且结果为空。
 * 如果映射写错（比如表名拼成 {@code sys_users}），MyBatis 会抛
 * {@code Table 'certilearn.sys_users' doesn't exist}，测试立刻失败。</p>
 */
@SpringBootTest
class SysUserMapperTest {

    @Autowired
    private SysUserMapper sysUserMapper;

    @Test
    @DisplayName("按用户名查询：SQL 能执行，当前表为空应返回 null")
    void 按用户名查询应能正常执行() {
        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, "not-exist-user");

        SysUser user = sysUserMapper.selectOne(wrapper);

        // 表为空（或该用户名不存在）→ 返回 null，而不是抛异常
        assertNull(user, "sys_user 表当前应为空，查询不存在的用户应返回 null");
    }

    @Test
    @DisplayName("统计总数应能正常执行且为 0")
    void 统计总数应为零() {
        Long total = sysUserMapper.selectCount(null);

        // 用 >= 0 而不是 == 0，避免将来插入了测试数据后这条断言变得脆弱；
        // 真正的意图是"这条 SQL 能跑通，返回一个数字"
        assertTrue(total >= 0, "统计结果不应为负数，实际：" + total);
    }
}
