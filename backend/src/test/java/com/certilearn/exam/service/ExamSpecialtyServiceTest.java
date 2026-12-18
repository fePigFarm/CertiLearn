package com.certilearn.exam.service;

import com.certilearn.common.exception.BizException;
import com.certilearn.common.result.PageResult;
import com.certilearn.exam.dto.ExamSpecialtyQuery;
import com.certilearn.exam.dto.ExamSpecialtySaveDTO;
import com.certilearn.exam.vo.admin.ExamSpecialtyAdminVO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link ExamSpecialtyService} 集成测试（真实 MySQL，事务回滚）。
 *
 * <p>本模块唯一的硬规则是「只能挂在专业科目下」——数据库表达不了
 * （要跨表读 {@code exam_year_subject.is_specialty}），也是最容易写漏的一条。</p>
 *
 * <p>另一个特点是<b>没有引用保护</b>：专业是叶子节点，删除不需要检查下游。
 * 所以这里的删除测试只需要验证「能删」和「删了能重建」。</p>
 */
@SpringBootTest
@Transactional
class ExamSpecialtyServiceTest {

    @Autowired
    private ExamSpecialtyService service;
    @Autowired
    private JdbcTemplate jdbc;

    // =====================================================================
    // 核心规则：只能挂在专业科目下
    // =====================================================================

    @Test
    @DisplayName("挂在专业科目下成功，详情带出父级科目、项目与年度")
    void createUnderSpecialtySubject() {
        Fixture f = fixture("一级建造师", 2026, "专业工程管理与实务", true);

        Long id = service.create(dto(f.yearSubjectId, "建筑工程", "BUILDING"));

        ExamSpecialtyAdminVO vo = service.detail(id);
        assertEquals("建筑工程", vo.getName());
        assertEquals("BUILDING", vo.getCode());
        assertEquals("专业工程管理与实务", vo.getYearSubjectName());
        assertTrue(vo.getYearSubjectIsSpecialty(), "父级应为专业科目");
        assertEquals("一级建造师", vo.getProjectName());
        assertEquals(2026, vo.getExamYear());
        assertEquals("ENABLED", vo.getStatus());
        assertNotNull(vo.getCreatedAt());
    }

    @Test
    @DisplayName("挂在公共科目下被拒绝，抛 409 并说明原因")
    void rejectUnderPublicSubject() {
        Fixture f = fixture("一级建造师", 2026, "建设工程经济", false);

        BizException e = assertThrows(BizException.class,
                () -> service.create(dto(f.yearSubjectId, "建筑工程", "BUILDING")));
        assertEquals(409, e.getCode());
        assertTrue(e.getMessage().contains("专业科目"),
                "提示应说明原因，实际：" + e.getMessage());
    }

    @Test
    @DisplayName("修改时改挂到公共科目也被拒绝")
    void rejectMoveToPublicSubjectOnUpdate() {
        Fixture specialty = fixture("一级建造师", 2026, "专业工程管理与实务", true);
        Fixture publicSubject = fixture("一级建造师", 2026, "建设工程经济", false);
        Long id = service.create(dto(specialty.yearSubjectId, "建筑工程", "BUILDING"));

        BizException e = assertThrows(BizException.class,
                () -> service.update(id, dto(publicSubject.yearSubjectId, "建筑工程", "BUILDING")));
        assertEquals(409, e.getCode());
        assertEquals(specialty.yearSubjectId, service.detail(id).getYearSubjectId(),
                "拒绝后父级不应改变");
    }

    @Test
    @DisplayName("父级年度科目不存在抛 404（与「不是专业科目」区分开）")
    void rejectMissingYearSubject() {
        assertEquals(404, assertThrows(BizException.class,
                () -> service.create(dto(1L, "建筑工程", "BUILDING"))).getCode());
    }

    @Test
    @DisplayName("父级已逻辑删除时抛 404")
    void rejectDeletedYearSubject() {
        Fixture f = fixture("一级建造师", 2026, "专业工程管理与实务", true);
        jdbc.update("UPDATE exam_year_subject SET deleted = 1 WHERE id = ?", f.yearSubjectId);

        assertEquals(404, assertThrows(BizException.class,
                () -> service.create(dto(f.yearSubjectId, "建筑工程", "BUILDING"))).getCode());
    }

    // =====================================================================
    // 编码唯一（同科目内）
    // =====================================================================

    @Test
    @DisplayName("同一科目下编码重复抛 409")
    void rejectDuplicateCodeInSameSubject() {
        Fixture f = fixture("一级建造师", 2026, "专业工程管理与实务", true);
        service.create(dto(f.yearSubjectId, "建筑工程", "BUILDING"));

        BizException e = assertThrows(BizException.class,
                () -> service.create(dto(f.yearSubjectId, "建筑工程（重复）", "BUILDING")));
        assertEquals(409, e.getCode());
        assertTrue(e.getMessage().contains("BUILDING"));
    }

    @Test
    @DisplayName("不同科目下可以有相同编码——唯一键含 year_subject_id")
    void sameCodeAllowedAcrossSubjects() {
        Fixture a = fixture("一级建造师", 2026, "专业工程管理与实务", true);
        Fixture b = fixture("二级建造师", 2026, "专业工程管理与实务", true);

        assertNotNull(service.create(dto(a.yearSubjectId, "建筑工程", "BUILDING")));
        assertNotNull(service.create(dto(b.yearSubjectId, "建筑工程", "BUILDING")),
                "同一项目不同科目/或不同项目下，同编码应允许");
    }

    @Test
    @DisplayName("编码为空时不校验唯一性，允许同科目多条")
    void nullCodeAllowsDuplicates() {
        Fixture f = fixture("一级建造师", 2026, "专业工程管理与实务", true);
        assertNotNull(service.create(dto(f.yearSubjectId, "专业A", null)));
        assertNotNull(service.create(dto(f.yearSubjectId, "专业B", null)));
    }

    @Test
    @DisplayName("修改时排除自身：编码不变也能保存")
    void updateExcludesSelf() {
        Fixture f = fixture("一级建造师", 2026, "专业工程管理与实务", true);
        Long id = service.create(dto(f.yearSubjectId, "建筑工程", "BUILDING"));

        service.update(id, dto(f.yearSubjectId, "建筑工程（改名）", "BUILDING"));

        assertEquals("建筑工程（改名）", service.detail(id).getName());
    }

    @Test
    @DisplayName("编码首尾空格会被规范化，避免插入看起来重复的两条")
    void codeIsTrimmed() {
        Fixture f = fixture("一级建造师", 2026, "专业工程管理与实务", true);
        service.create(dto(f.yearSubjectId, "建筑工程", "BUILDING"));

        BizException e = assertThrows(BizException.class,
                () -> service.create(dto(f.yearSubjectId, "建筑工程2", "  BUILDING  ")));
        assertEquals(409, e.getCode(), "去空格后应判定为重复");
    }

    // =====================================================================
    // 删除与重建
    // =====================================================================

    @Test
    @DisplayName("删除后可以重新添加同编码专业——active_unique 不占用组合键")
    void canRecreateAfterDelete() {
        Fixture f = fixture("一级建造师", 2026, "专业工程管理与实务", true);

        Long first = service.create(dto(f.yearSubjectId, "建筑工程", "BUILDING"));
        service.delete(first);
        assertThrows(BizException.class, () -> service.detail(first), "删除后查不到");

        Long second = service.create(dto(f.yearSubjectId, "建筑工程", "BUILDING"));
        assertNotNull(second);

        // 再删再加，验证允许多条历史
        service.delete(second);
        assertNotNull(service.create(dto(f.yearSubjectId, "建筑工程", "BUILDING")));

        Integer history = jdbc.queryForObject(
                "SELECT COUNT(*) FROM exam_specialty WHERE year_subject_id = ? AND code = ?",
                Integer.class, f.yearSubjectId, "BUILDING");
        assertEquals(3, history, "三条历史都应保留在表中");
    }

    @Test
    @DisplayName("未删除的重复编码仍被唯一索引拦下")
    void duplicateActiveRejected() {
        Fixture f = fixture("一级建造师", 2026, "专业工程管理与实务", true);
        service.create(dto(f.yearSubjectId, "建筑工程", "BUILDING"));

        // 绕过 Service 预检直接插，验证索引兜底
        com.certilearn.exam.entity.ExamSpecialty direct = new com.certilearn.exam.entity.ExamSpecialty();
        direct.setYearSubjectId(f.yearSubjectId);
        direct.setName("绕过预检");
        direct.setCode("BUILDING");
        direct.setStatus("ENABLED");

        assertThrows(DuplicateKeyException.class,
                () -> examSpecialtyMapper.insert(direct),
                "uk_subject_code 应拦住绕过预检的重复插入");
    }

    @Test
    @DisplayName("删除不存在的记录抛 404；id 非法抛 400")
    void deleteNotFoundAndBadId() {
        assertEquals(404, assertThrows(BizException.class, () -> service.delete(1L)).getCode());
        assertEquals(400, assertThrows(BizException.class, () -> service.delete(0L)).getCode());
    }

    // =====================================================================
    // 查询与筛选
    // =====================================================================

    @Test
    @DisplayName("列表：按年度科目下钻，带出父级信息")
    void pageByYearSubject() {
        Fixture f = fixture("一级建造师", 2026, "专业工程管理与实务", true);
        service.create(dto(f.yearSubjectId, "市政公用工程", "MUNICIPAL"));
        service.create(dto(f.yearSubjectId, "建筑工程", "BUILDING"));

        ExamSpecialtyQuery query = new ExamSpecialtyQuery();
        query.setYearSubjectId(f.yearSubjectId);
        PageResult<ExamSpecialtyAdminVO> page = service.page(query);

        assertEquals(2L, page.getTotal());
        // 不断言具体顺序：中文排序依赖 collation（utf8mb4_0900_ai_ci 按 Unicode 码点，
        // "市"(U+5E02) < "建"(U+5EFA)），写死顺序会让测试与数据库配置耦合。
        // 真正要验证的是「两条都属于同一父级且父级信息完整」。
        Set<String> names = page.getList().stream()
                .map(ExamSpecialtyAdminVO::getName)
                .collect(Collectors.toSet());
        assertEquals(Set.of("市政公用工程", "建筑工程"), names);
        for (ExamSpecialtyAdminVO vo : page.getList()) {
            assertEquals("专业工程管理与实务", vo.getYearSubjectName());
            assertEquals("一级建造师", vo.getProjectName());
            assertEquals(2026, vo.getExamYear());
        }
    }

    @Test
    @DisplayName("列表：关键字跨科目查同名专业")
    void pageByKeywordAcrossSubjects() {
        Fixture a = fixture("一级建造师", 2026, "专业工程管理与实务", true);
        Fixture b = fixture("二级建造师", 2026, "专业工程管理与实务", true);
        String token = "TK" + UUID.randomUUID().toString().substring(0, 8);

        service.create(dto(a.yearSubjectId, token + "建筑工程", "B1-" + token));
        service.create(dto(b.yearSubjectId, token + "建筑工程", "B2-" + token));
        service.create(dto(a.yearSubjectId, token + "市政工程", "M1-" + token));

        ExamSpecialtyQuery query = new ExamSpecialtyQuery();
        query.setKeyword(token);
        assertEquals(3L, service.page(query).getTotal(), "跨科目共 3 条");

        // 加科目条件后应只剩本科目的
        ExamSpecialtyQuery scoped = new ExamSpecialtyQuery();
        scoped.setKeyword(token);
        scoped.setYearSubjectId(a.yearSubjectId);
        assertEquals(2L, service.page(scoped).getTotal(),
                "科目条件必须与关键字 OR 分组正确组合");
    }

    @Test
    @DisplayName("列表：关键字同时匹配名称与编码")
    void pageKeywordMatchesNameOrCode() {
        Fixture f = fixture("一级建造师", 2026, "专业工程管理与实务", true);
        String token = "KW" + UUID.randomUUID().toString().substring(0, 8);

        service.create(dto(f.yearSubjectId, token + "名称命中", "C1-" + token));
        service.create(dto(f.yearSubjectId, "别的名字", token + "-CODE"));

        ExamSpecialtyQuery byName = new ExamSpecialtyQuery();
        byName.setKeyword(token);
        assertEquals(2L, service.page(byName).getTotal(), "名称和编码各命中一条");
    }

    @Test
    @DisplayName("列表：按状态筛选；空白状态视为不筛选")
    void pageByStatus() {
        Fixture f = fixture("一级建造师", 2026, "专业工程管理与实务", true);
        service.create(dto(f.yearSubjectId, "启用专业", "E1"));

        ExamSpecialtySaveDTO disabled = dto(f.yearSubjectId, "停用专业", "D1");
        disabled.setStatus("DISABLED");
        service.create(disabled);

        ExamSpecialtyQuery byStatus = new ExamSpecialtyQuery();
        byStatus.setYearSubjectId(f.yearSubjectId);
        byStatus.setStatus("DISABLED");
        assertEquals(1L, service.page(byStatus).getTotal());

        ExamSpecialtyQuery blank = new ExamSpecialtyQuery();
        blank.setYearSubjectId(f.yearSubjectId);
        blank.setStatus("   ");
        assertEquals(2L, service.page(blank).getTotal(), "空白状态应被当作「不筛选」");
    }

    @Test
    @DisplayName("列表：父级被删后专业仍可见，父级字段为空（LEFT JOIN 语义）")
    void pageKeepsRowWhenParentDeleted() {
        Fixture f = fixture("一级建造师", 2026, "专业工程管理与实务", true);
        // 用随机 token 做名称，避免撞上开发库里已有的真实专业数据。
        // 本方法断言的是"绝对条数"，若关键字过于宽泛（如"建筑工程"），
        // 开发库中任何含该词的数据都会让断言失败。
        String token = "LJ" + UUID.randomUUID().toString().substring(0, 8);
        Long id = service.create(dto(f.yearSubjectId, token + "-建筑工程", "BUILDING"));

        jdbc.update("UPDATE exam_year_subject SET deleted = 1 WHERE id = ?", f.yearSubjectId);

        ExamSpecialtyQuery query = new ExamSpecialtyQuery();
        query.setKeyword(token);
        PageResult<ExamSpecialtyAdminVO> page = service.page(query);

        assertEquals(1L, page.getTotal(), "专业本身不应因父级被删而消失");
        ExamSpecialtyAdminVO vo = page.getList().stream()
                .filter(v -> v.getId().equals(id)).findFirst().orElseThrow();
        assertNull(vo.getYearSubjectName(), "父级名称为空，前端展示兜底文案");
        assertNull(vo.getProjectName());
        assertNull(vo.getYearSubjectIsSpecialty(), "父级被删时该字段为 null（JOIN 不到）");
    }

    // =====================================================================
    // 校验与边界
    // =====================================================================

    @Test
    @DisplayName("状态取值非法抛 400（新建与筛选都拦）")
    void rejectInvalidStatus() {
        Fixture f = fixture("一级建造师", 2026, "专业工程管理与实务", true);
        ExamSpecialtySaveDTO form = dto(f.yearSubjectId, "建筑工程", "BUILDING");
        form.setStatus("VIEWABLE");

        assertEquals(400, assertThrows(BizException.class,
                () -> service.create(form)).getCode());

        ExamSpecialtyQuery query = new ExamSpecialtyQuery();
        query.setStatus("VIEWABLE");
        assertEquals(400, assertThrows(BizException.class,
                () -> service.page(query)).getCode());
    }

    @Test
    @DisplayName("详情：不存在抛 404，id 非法抛 400")
    void detailNotFoundAndBadId() {
        assertEquals(404, assertThrows(BizException.class,
                () -> service.detail(1L)).getCode());
        assertEquals(400, assertThrows(BizException.class,
                () -> service.detail(0L)).getCode());
    }

    @Test
    @DisplayName("修改：路径 ID 覆盖请求体 ID")
    void updateIgnoresBodyId() {
        Fixture f = fixture("一级建造师", 2026, "专业工程管理与实务", true);
        Long idA = service.create(dto(f.yearSubjectId, "建筑工程", "BUILDING"));

        ExamSpecialtySaveDTO tamper = dto(f.yearSubjectId, "被篡改的名字", "BUILDING");
        tamper.setId(999L);
        service.update(idA, tamper);

        assertEquals("被篡改的名字", service.detail(idA).getName());
    }

    // =====================================================================
    // 工具方法
    // =====================================================================

    @Autowired
    private com.certilearn.exam.mapper.ExamSpecialtyMapper examSpecialtyMapper;

    private record Fixture(Long projectId, Long yearId, Long yearSubjectId) {
    }

    /**
     * 造一条完整的父级链路：项目 → 年度 → 科目 → 年度科目。
     *
     * @param isSpecialty 年度科目的分类，决定能否挂专业
     */
    private Fixture fixture(String projectName, int examYear,
                           String subjectName, boolean isSpecialty) {
        Long projectId = Math.abs(UUID.randomUUID().getMostSignificantBits());
        jdbc.update("""
                INSERT INTO exam_project (id, name, code, sort, status)
                VALUES (?, ?, ?, 0, 'ENABLED')
                """, projectId, projectName, "P-" + projectId);

        Long yearId = Math.abs(UUID.randomUUID().getMostSignificantBits());
        jdbc.update("""
                INSERT INTO exam_project_year (id, project_id, exam_year, enrollment_status, display_status)
                VALUES (?, ?, ?, 'NOT_STARTED', 'ENABLED')
                """, yearId, projectId, examYear);

        Long subjectId = Math.abs(UUID.randomUUID().getMostSignificantBits());
        jdbc.update("""
                INSERT INTO exam_subject (id, project_id, name, status)
                VALUES (?, ?, ?, 'ENABLED')
                """, subjectId, projectId, subjectName);

        Long yearSubjectId = Math.abs(UUID.randomUUID().getMostSignificantBits());
        jdbc.update("""
                INSERT INTO exam_year_subject
                    (id, project_year_id, subject_id, name_snapshot, sort, is_specialty, status)
                VALUES (?, ?, ?, ?, 0, ?, 'ENABLED')
                """, yearSubjectId, yearId, subjectId, subjectName, isSpecialty ? 1 : 0);

        return new Fixture(projectId, yearId, yearSubjectId);
    }

    private ExamSpecialtySaveDTO dto(Long yearSubjectId, String name, String code) {
        ExamSpecialtySaveDTO form = new ExamSpecialtySaveDTO();
        form.setYearSubjectId(yearSubjectId);
        form.setName(name);
        form.setCode(code);
        form.setStatus("ENABLED");
        return form;
    }
}
