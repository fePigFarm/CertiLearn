package com.certilearn.system.service;

import com.certilearn.common.exception.BizException;
import com.certilearn.common.result.PageResult;
import com.certilearn.system.dto.SysPermissionQuery;
import com.certilearn.system.vo.SysPermissionAdminVO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link SysPermissionService} 的验证。
 *
 * <p>直接连真实数据库，验证四件事：</p>
 * <ol>
 *   <li>实体映射正确（表名、列名都对得上）</li>
 *   <li>分页与排序生效</li>
 *   <li>关键字搜索能同时匹配名称和编码</li>
 *   <li>{@code roleCount} 正确统计（验证批量查询没有 N+1）</li>
 * </ol>
 *
 * <p>依赖种子数据：{@code seed_rbac.sql}（20 个考试权限）
 * 和 {@code seed_system_permissions.sql}（9 个系统权限），共 29 个。</p>
 */
@SpringBootTest
class SysPermissionServiceTest {

    @Autowired
    private SysPermissionService permissionService;

    @Test
    @DisplayName("默认查询应返回全部 29 个权限，按 sort 升序")
    void 默认查询应返回全部权限() {
        SysPermissionQuery query = new SysPermissionQuery();
        PageResult<SysPermissionAdminVO> result = permissionService.page(query);

        assertEquals(29, result.getTotal(), "应有 29 个权限（20 考试 + 9 系统）");
        assertEquals(29, result.getList().size(), "默认 pageSize=200，应一次返回全部");

        // 验证排序：第一个应该是 sort 最小的 exam:project:view（sort=10）
        SysPermissionAdminVO first = result.getList().get(0);
        assertEquals("exam:project:view", first.getCode(), "应按 sort 升序，第一个是 sort=10 的权限");

        // 验证最后一个是 sort 最大的 system:permission:view（sort=80）
        SysPermissionAdminVO last = result.getList().get(result.getList().size() - 1);
        assertEquals("system:permission:view", last.getCode());
    }

    @Test
    @DisplayName("实体映射应正确：所有字段都不为 null（除 parentId 外）")
    void 实体映射应正确() {
        SysPermissionQuery query = new SysPermissionQuery();
        query.setPageSize(1L);
        SysPermissionAdminVO vo = permissionService.page(query).getList().get(0);

        // 这几个字段来自数据库不同列，任何一个映射错都会变 null
        assertNotNull(vo.getId(), "id 映射失败");
        assertNotNull(vo.getName(), "name 映射失败");
        assertNotNull(vo.getCode(), "code 映射失败");
        assertNotNull(vo.getType(), "type 映射失败");
        assertNotNull(vo.getSort(), "sort 映射失败");
        assertNotNull(vo.getStatus(), "status 映射失败");
        // parentId 当前全是 null（都是顶级权限），不能断言非空
        assertNotNull(vo.getRoleCount(), "roleCount 应由 Service 填充");
    }

    @Test
    @DisplayName("关键字搜索应同时匹配名称与编码")
    void 关键字应匹配名称与编码() {
        // ① 搜中文名
        SysPermissionQuery byName = new SysPermissionQuery();
        byName.setKeyword("考试项目");
        PageResult<SysPermissionAdminVO> nameResult = permissionService.page(byName);
        assertTrue(nameResult.getTotal() >= 4, "「考试项目」应匹配至少 4 个权限（增删改查）");
        assertTrue(nameResult.getList().stream()
                .allMatch(v -> v.getName().contains("考试项目")));

        // ② 搜编码片段
        SysPermissionQuery byCode = new SysPermissionQuery();
        byCode.setKeyword("system:role");
        PageResult<SysPermissionAdminVO> codeResult = permissionService.page(byCode);
        assertEquals(4, codeResult.getTotal(), "system:role 应有 4 个权限（增删改查）");
        assertTrue(codeResult.getList().stream()
                .allMatch(v -> v.getCode().startsWith("system:role")));
    }

    @Test
    @DisplayName("按类型筛选应生效")
    void 按类型筛选应生效() {
        SysPermissionQuery query = new SysPermissionQuery();
        query.setType("API");
        PageResult<SysPermissionAdminVO> result = permissionService.page(query);

        assertEquals(29, result.getTotal(), "当前所有权限都是 API 类型");
        assertTrue(result.getList().stream().allMatch(v -> "API".equals(v.getType())));

        // 筛选一个不存在的类型
        query.setType("MENU");
        assertEquals(0, permissionService.page(query).getTotal(), "当前没有 MENU 类型权限");
    }

    @Test
    @DisplayName("roleCount 应正确统计：超级管理员拥有全部权限，所以都是 1")
    void roleCount应正确统计() {
        SysPermissionQuery query = new SysPermissionQuery();
        PageResult<SysPermissionAdminVO> result = permissionService.page(query);

        // 种子数据只有 ROLE_ADMIN 一个角色，且拥有全部 29 个权限
        assertTrue(result.getList().stream().allMatch(v -> v.getRoleCount() == 1L),
                "所有权限都应被 1 个角色（超级管理员）使用，实际："
                        + result.getList().stream()
                        .filter(v -> v.getRoleCount() != 1L)
                        .map(v -> v.getCode() + "=" + v.getRoleCount())
                        .toList());
    }

    @Test
    @DisplayName("详情应返回单个权限，含正确的 roleCount")
    void 详情应返回单条() {
        // 先查列表拿到一个真实ID
        SysPermissionQuery query = new SysPermissionQuery();
        query.setPageSize(1L);
        SysPermissionAdminVO fromList = permissionService.page(query).getList().get(0);

        SysPermissionAdminVO detail = permissionService.detail(fromList.getId());

        assertEquals(fromList.getId(), detail.getId());
        assertEquals(fromList.getCode(), detail.getCode());
        assertEquals(1L, detail.getRoleCount(), "超级管理员拥有此权限");
    }

    @Test
    @DisplayName("查询不存在的权限应抛 404")
    void 不存在的权限应抛404() {
        BizException e = assertThrows(BizException.class,
                () -> permissionService.detail(999999L));
        assertEquals(404, e.getCode());
        assertEquals("权限不存在", e.getMessage());
    }

    @Test
    @DisplayName("分页应生效：pageSize=5 时只返回 5 条，total 仍是 29")
    void 分页应生效() {
        SysPermissionQuery query = new SysPermissionQuery();
        query.setPageSize(5L);
        query.setPageNum(1L);

        PageResult<SysPermissionAdminVO> page1 = permissionService.page(query);
        assertEquals(5, page1.getList().size(), "第 1 页应有 5 条");
        assertEquals(29, page1.getTotal(), "总数不受分页影响");

        // 第 2 页应该是不重复的另一批
        query.setPageNum(2L);
        PageResult<SysPermissionAdminVO> page2 = permissionService.page(query);
        assertEquals(5, page2.getList().size());

        List<Long> page1Ids = page1.getList().stream().map(SysPermissionAdminVO::getId).toList();
        List<Long> page2Ids = page2.getList().stream().map(SysPermissionAdminVO::getId).toList();
        assertTrue(page1Ids.stream().noneMatch(page2Ids::contains), "两页不应有重复记录");

        // 最后一页：29 条 / 每页 5 条 = 6 页，第 6 页应有 4 条
        query.setPageNum(6L);
        assertEquals(4, permissionService.page(query).getList().size());
    }

    @Test
    @DisplayName("空关键字不应影响查询（不能拼出 LIKE '%%' 之外的意外条件）")
    void 空关键字不应影响查询() {
        SysPermissionQuery query = new SysPermissionQuery();
        query.setKeyword("   ");   // 纯空格
        assertEquals(29, permissionService.page(query).getTotal(), "空白关键字应视为未传");

        query.setKeyword("");
        assertEquals(29, permissionService.page(query).getTotal());

        query.setKeyword(null);
        assertEquals(29, permissionService.page(query).getTotal());
    }

    @Test
    @DisplayName("搜不到时返回空列表而不是报错")
    void 搜不到应返回空() {
        SysPermissionQuery query = new SysPermissionQuery();
        query.setKeyword("完全不存在的关键字xyz");
        PageResult<SysPermissionAdminVO> result = permissionService.page(query);

        assertEquals(0, result.getTotal());
        assertTrue(result.getList().isEmpty());
        assertFalse(result.getList() == null, "应返回空列表而不是 null");
    }
}
