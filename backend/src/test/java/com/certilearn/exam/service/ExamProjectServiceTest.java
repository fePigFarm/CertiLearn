package com.certilearn.exam.service;

import com.certilearn.common.exception.BizException;
import com.certilearn.common.result.PageResult;
import com.certilearn.exam.dto.ExamProjectQuery;
import com.certilearn.exam.dto.ExamProjectSaveDTO;
import com.certilearn.exam.vo.admin.ExamProjectAdminVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link ExamProjectService} 集成测试。
 *
 * <p>为什么用 {@code @SpringBootTest} 而不是 mock Mapper：Service 的价值在于<b>编排</b>
 * （校验 + Mapper + Converter 的组合），mock 掉 Mapper 就等于把要验证的东西全替换掉了。
 * 这里要验证的是"业务规则在真实数据库上是否成立"。</p>
 *
 * <p>{@code @Transactional} 让每个测试方法结束后回滚，不污染开发库。</p>
 *
 * <h3>为什么每个测试前还要清空 exam_project</h3>
 * <p>回滚只能清掉<b>本测试插入</b>的数据，清不掉开发库里已有的行。
 * 而分页类断言写的是绝对条数（total = 15、关键字匹配 1 条），
 * 只要库里有历史数据就会失败——例如手工建的「注册安全工程师」会让
 * {@code pageByKeyword("安全")} 查到 2 条。</p>
 *
 * <p>用 {@code @BeforeEach} + {@code DELETE}（而非 {@code TRUNCATE}）：
 * {@code TRUNCATE} 会隐式提交，破坏 {@code @Transactional} 回滚；
 * {@code DELETE} 在测试事务内执行，结束后随事务回滚，不污染开发库。
 * 走 {@link JdbcTemplate} 是为了绕开 MyBatis 的 {@code BlockAttackInnerInterceptor}
 * ——无 WHERE 的 Mapper 删除会被它拦下。</p>
 */
@SpringBootTest
@Transactional
class ExamProjectServiceTest {

    @Autowired
    private ExamProjectService examProjectService;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void clearExamProject() {
        jdbc.update("DELETE FROM exam_project");
    }

    // =====================================================================
    // 新增
    // =====================================================================

    @Test
    @DisplayName("新增成功，返回雪花ID")
    void createSuccess() {
        ExamProjectSaveDTO dto = newDto("一级建造师", "SVC-01", 2026);

        Long id = examProjectService.create(dto);

        assertNotNull(id);
        assertEquals(19, String.valueOf(id).length(), "应为 19 位雪花ID");
    }

    @Test
    @DisplayName("新增时传了 id 会被忽略，仍由 MP 生成")
    void createIgnoresProvidedId() {
        ExamProjectSaveDTO dto = newDto("忽略ID测试", "SVC-02", 2026);
        dto.setId(999L);   // 故意传一个 id

        Long id = examProjectService.create(dto);

        assertNotNull(id);
        assertTrue(id != 999L, "新增场景不应接受外部指定的 id");
    }

    @Test
    @DisplayName("新增重复编码抛 409")
    void createDuplicateCodeThrows() {
        examProjectService.create(newDto("项目A", "DUP-01", 2026));

        ExamProjectSaveDTO dup = newDto("项目B", "DUP-01", 2026);

        BizException e = assertThrows(BizException.class, () -> examProjectService.create(dup));
        assertEquals(409, e.getCode());
        assertTrue(e.getMessage().contains("DUP-01"));
    }

    @Test
    @DisplayName("编码为空时不校验唯一性，允许新增多条")
    void createWithoutCodeAllowed() {
        ExamProjectSaveDTO a = newDto("无编码A", null, 2026);
        ExamProjectSaveDTO b = newDto("无编码B", null, 2026);

        assertNotNull(examProjectService.create(a));
        assertNotNull(examProjectService.create(b));
    }

    // =====================================================================
    // 查询
    // =====================================================================

    @Test
    @DisplayName("详情：不存在抛 404")
    void detailNotFound() {
        BizException e = assertThrows(BizException.class,
                () -> examProjectService.detail(1L));
        assertEquals(404, e.getCode());
        assertEquals("考试项目不存在", e.getMessage());
    }

    @Test
    @DisplayName("详情：id 为空抛 400")
    void detailNullId() {
        BizException e = assertThrows(BizException.class,
                () -> examProjectService.detail(null));
        assertEquals(400, e.getCode());
    }

    @Test
    @DisplayName("详情：返回的 VO 不含 deleted，ID 为 Long 类型交由序列化层处理")
    void detailReturnsVO() {
        Long id = examProjectService.create(newDto("详情测试", "SVC-DETAIL", 2026));

        ExamProjectAdminVO vo = examProjectService.detail(id);

        assertEquals("详情测试", vo.getName());
        assertEquals("SVC-DETAIL", vo.getCode());
        assertEquals(2026, vo.getMainYear());
        // VO 类没有 deleted 字段，编译期即可验证
        assertNotNull(vo.getCreatedAt(), "created_at 应由数据库默认值填充");
    }

    @Test
    @DisplayName("分页：total 与每页条数正确")
    void pageWorks() {
        for (int i = 1; i <= 15; i++) {
            examProjectService.create(newDto("分页项目" + i, "PG-SVC-" + i, 2026));
        }

        ExamProjectQuery query = new ExamProjectQuery();
        query.setPageNum(1L);
        query.setPageSize(10L);

        PageResult<ExamProjectAdminVO> result = examProjectService.page(query);

        assertEquals(15L, result.getTotal());
        assertEquals(10, result.getList().size());
        assertEquals(1L, result.getPageNum());
        assertEquals(10L, result.getPageSize());
    }

    @Test
    @DisplayName("分页：关键字同时匹配名称与编码")
    void pageByKeyword() {
        examProjectService.create(newDto("注册安全工程师", "ANQUAN-01", 2026));
        examProjectService.create(newDto("一级建造师", "JZS-KW-01", 2026));

        // 按名称匹配
        ExamProjectQuery byName = new ExamProjectQuery();
        byName.setKeyword("安全");
        PageResult<ExamProjectAdminVO> nameResult = examProjectService.page(byName);
        assertEquals(1L, nameResult.getTotal());
        assertEquals("注册安全工程师", nameResult.getList().get(0).getName());

        // 按编码匹配（验证 OR 分支生效，且没被其他条件绕过）
        ExamProjectQuery byCode = new ExamProjectQuery();
        byCode.setKeyword("JZS-KW");
        PageResult<ExamProjectAdminVO> codeResult = examProjectService.page(byCode);
        assertEquals(1L, codeResult.getTotal());
        assertEquals("一级建造师", codeResult.getList().get(0).getName());
    }

    @Test
    @DisplayName("分页：状态筛选与关键字组合时，OR 不被绕过")
    void pageKeywordAndStatusCombined() {
        ExamProjectSaveDTO enabled = newDto("组合测试启用", "COMBO-01", 2026);
        enabled.setStatus("ENABLED");
        examProjectService.create(enabled);

        ExamProjectSaveDTO disabled = newDto("组合测试停用", "COMBO-02", 2026);
        disabled.setStatus("DISABLED");
        examProjectService.create(disabled);

        ExamProjectQuery query = new ExamProjectQuery();
        query.setKeyword("组合测试");
        query.setStatus("ENABLED");

        PageResult<ExamProjectAdminVO> result = examProjectService.page(query);

        // 若 wrapper 的括号分组写错，会变成 (status=? AND name LIKE ?) OR code LIKE ?，
        // 导致 DISABLED 那条也被查出来
        assertEquals(1L, result.getTotal(), "状态筛选必须与关键字条件正确组合");
        assertEquals("组合测试启用", result.getList().get(0).getName());
    }

    // =====================================================================
    // 修改
    // =====================================================================

    @Test
    @DisplayName("修改：路径 id 覆盖 DTO 里的 id，防止改到别人的数据")
    void updateUsesPathId() {
        Long idA = examProjectService.create(newDto("项目A", "UPD-A", 2026));
        Long idB = examProjectService.create(newDto("项目B", "UPD-B", 2026));

        ExamProjectSaveDTO dto = newDto("恶意改名", "UPD-A", 2026);
        dto.setId(idB);   // 请求体里塞了 B 的 id

        examProjectService.update(idA, dto);

        assertEquals("恶意改名", examProjectService.detail(idA).getName(), "应修改路径上的 id");
        assertEquals("项目B", examProjectService.detail(idB).getName(), "B 不应被修改");
    }

    @Test
    @DisplayName("修改：编码与他人重复时抛 409")
    void updateDuplicateCodeThrows() {
        Long idA = examProjectService.create(newDto("项目A", "UPD-DUP-A", 2026));
        examProjectService.create(newDto("项目B", "UPD-DUP-B", 2026));

        ExamProjectSaveDTO dto = newDto("项目A改名", "UPD-DUP-B", 2026);

        BizException e = assertThrows(BizException.class,
                () -> examProjectService.update(idA, dto));
        assertEquals(409, e.getCode());
    }

    @Test
    @DisplayName("修改：编码不变时不应误判为重复")
    void updateSameCodeAllowed() {
        Long id = examProjectService.create(newDto("原名", "UPD-SAME", 2026));

        ExamProjectSaveDTO dto = newDto("新名", "UPD-SAME", 2026);

        examProjectService.update(id, dto);

        assertEquals("新名", examProjectService.detail(id).getName());
    }

    @Test
    @DisplayName("修改：不存在的项目抛 404")
    void updateNotFound() {
        ExamProjectSaveDTO dto = newDto("不存在", "UPD-NF", 2026);

        BizException e = assertThrows(BizException.class,
                () -> examProjectService.update(1L, dto));
        assertEquals(404, e.getCode());
    }

    @Test
    @DisplayName("修改：未传的字段保持原值（updateById 只更新非 null）")
    void updateKeepsNullFields() {
        ExamProjectSaveDTO create = newDto("原描述项目", "UPD-NULL", 2026);
        create.setDescription("原始描述");
        Long id = examProjectService.create(create);

        ExamProjectSaveDTO patch = new ExamProjectSaveDTO();
        patch.setName("只改名字");
        // description 为 null

        examProjectService.update(id, patch);

        ExamProjectAdminVO vo = examProjectService.detail(id);
        assertEquals("只改名字", vo.getName());
        assertEquals("原始描述", vo.getDescription(), "未设置的字段不应被 null 覆盖");
    }

    // =====================================================================
    // 删除
    // =====================================================================

    @Test
    @DisplayName("删除：逻辑删除后查不到")
    void deleteHidesRecord() {
        Long id = examProjectService.create(newDto("待删除", "DEL-01", 2026));

        examProjectService.delete(id);

        BizException e = assertThrows(BizException.class,
                () -> examProjectService.detail(id));
        assertEquals(404, e.getCode());
    }

    @Test
    @DisplayName("删除：不存在的项目抛 404")
    void deleteNotFound() {
        BizException e = assertThrows(BizException.class,
                () -> examProjectService.delete(1L));
        assertEquals(404, e.getCode());
    }

    @Test
    @DisplayName("删除：逻辑删除后编码不可复用（唯一索引不释放），抛 DuplicateKeyException")
    void deleteDoesNotReleaseCode() {
        Long id = examProjectService.create(newDto("首个", "DEL-REUSE", 2026));
        examProjectService.delete(id);

        // 逻辑删除只是把 deleted 置 1，物理行仍在表中，uk_code 唯一索引依然占用该编码。
        // 所以：
        //   1. 应用层预检查不出冲突（selectCount 自动带 deleted = 0，查不到已删行）
        //   2. 插入时数据库唯一索引拦下，抛 DuplicateKeyException
        //   3. GlobalExceptionHandler 会把它转成 409「数据已存在，请勿重复提交」
        ExamProjectSaveDTO reuse = newDto("复用编码", "DEL-REUSE", 2026);

        org.springframework.dao.DuplicateKeyException e = assertThrows(
                org.springframework.dao.DuplicateKeyException.class,
                () -> examProjectService.create(reuse),
                "逻辑删除不释放唯一索引，应被数据库拦截为 DuplicateKeyException");
        assertTrue(e.getMessage().contains("uk_code") || e.getMessage().contains("Duplicate"),
                "应指向唯一索引冲突，实际：" + e.getMessage());
    }

    // =====================================================================
    // 工具方法
    // =====================================================================

    private ExamProjectSaveDTO newDto(String name, String code, Integer mainYear) {
        ExamProjectSaveDTO dto = new ExamProjectSaveDTO();
        dto.setName(name);
        dto.setCode(code);
        dto.setMainYear(mainYear);
        dto.setSort(0);
        dto.setStatus("ENABLED");
        return dto;
    }

    @Test
    @DisplayName("分页列表返回的 VO 字段完整")
    void pageReturnsCompleteVO() {
        Long id = examProjectService.create(newDto("字段完整性", "SVC-FULL", 2026));

        ExamProjectQuery query = new ExamProjectQuery();
        query.setKeyword("字段完整性");
        List<ExamProjectAdminVO> list = examProjectService.page(query).getList();

        assertEquals(1, list.size());
        ExamProjectAdminVO vo = list.get(0);
        assertEquals(id, vo.getId());
        assertEquals("字段完整性", vo.getName());
        assertEquals("SVC-FULL", vo.getCode());
        assertEquals("ENABLED", vo.getStatus());
        assertNotNull(vo.getCreatedAt());
        assertNotNull(vo.getUpdatedAt());
    }
}
