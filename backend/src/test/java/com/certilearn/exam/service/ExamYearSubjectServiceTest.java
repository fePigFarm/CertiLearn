package com.certilearn.exam.service;

import com.certilearn.common.exception.BizException;
import com.certilearn.common.result.PageResult;
import com.certilearn.exam.dto.ExamYearSubjectQuery;
import com.certilearn.exam.dto.ExamYearSubjectSaveDTO;
import com.certilearn.exam.vo.admin.ExamYearSubjectAdminVO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link ExamYearSubjectService} 集成测试（真实 MySQL，事务回滚）。
 *
 * <p>本模块的核心规则是「年度和科目须属于同一项目」——这是数据库表达不了的
 * 跨表约束，也是最容易写漏的一条。下面用专门的测试锁住它。</p>
 */
@SpringBootTest
@Transactional
class ExamYearSubjectServiceTest {

    @Autowired
    private ExamYearSubjectService service;
    @Autowired
    private JdbcTemplate jdbc;

    // =====================================================================
    // 核心规则：同项目校验
    // =====================================================================

    @Test
    @DisplayName("年度和科目属于同一项目时，创建成功且返回完整信息")
    void createWithinSameProject() {
        Long project = project("一级建造师");
        Long year = year(project, 2026);
        Long subject = subject(project, "建设工程经济");

        Long id = service.create(dto(year, subject, "建设工程经济", false));

        ExamYearSubjectAdminVO vo = service.detail(id);
        assertEquals(2026, vo.getExamYear());
        assertEquals("一级建造师", vo.getProjectName());
        assertEquals("建设工程经济", vo.getSubjectName());
        assertEquals("建设工程经济", vo.getNameSnapshot());
        assertTrue(!vo.getIsSpecialty());
        assertEquals("公共科目", vo.getSpecialtyLabel());
        assertNotNull(vo.getCreatedAt());
    }

    @Test
    @DisplayName("年度和科目跨项目时拒绝，抛 409")
    void rejectCrossProject() {
        Long projectA = project("一级建造师");
        Long projectB = project("注册会计师");
        Long yearOfA = year(projectA, 2026);
        Long subjectOfB = subject(projectB, "审计");

        BizException e = assertThrows(BizException.class,
                () -> service.create(dto(yearOfA, subjectOfB, "审计", false)));
        assertEquals(409, e.getCode());
        assertTrue(e.getMessage().contains("同一项目"), "提示应说明原因，实际：" + e.getMessage());
    }

    @Test
    @DisplayName("修改时改成跨项目组合也被拒绝")
    void rejectCrossProjectOnUpdate() {
        Long projectA = project("一级建造师");
        Long projectB = project("注册会计师");
        Long yearA = year(projectA, 2026);
        Long subjectA = subject(projectA, "建设工程经济");
        Long subjectB = subject(projectB, "审计");

        Long id = service.create(dto(yearA, subjectA, "建设工程经济", false));

        BizException e = assertThrows(BizException.class,
                () -> service.update(id, dto(yearA, subjectB, "审计", false)));
        assertEquals(409, e.getCode());
        assertEquals(subjectA, service.detail(id).getSubjectId(), "拒绝后关联不应改变");
    }

    // =====================================================================
    // 重复关联
    // =====================================================================

    @Test
    @DisplayName("同一年度重复添加同一门课抛 409")
    void rejectDuplicateInSameYear() {
        Long project = project("一级建造师");
        Long year = year(project, 2026);
        Long subject = subject(project, "建设工程经济");

        service.create(dto(year, subject, "建设工程经济", false));

        BizException e = assertThrows(BizException.class,
                () -> service.create(dto(year, subject, "重复添加", false)));
        assertEquals(409, e.getCode());
        assertTrue(e.getMessage().contains("已存在"));
    }

    @Test
    @DisplayName("同一门课可以挂到不同年度")
    void sameCourseAllowedInDifferentYears() {
        Long project = project("一级建造师");
        Long subject = subject(project, "建设工程经济");
        Long year2025 = year(project, 2025);
        Long year2026 = year(project, 2026);

        assertNotNull(service.create(dto(year2025, subject, "2025版", false)));
        assertNotNull(service.create(dto(year2026, subject, "2026版", false)),
                "同一门课在不同年度各挂一次是正常的");
    }

    @Test
    @DisplayName("修改时排除自身：不改关联也能保存")
    void updateExcludesSelf() {
        Long project = project("一级建造师");
        Long year = year(project, 2026);
        Long subject = subject(project, "建设工程经济");
        Long id = service.create(dto(year, subject, "原名", false));

        ExamYearSubjectSaveDTO form = dto(year, subject, "改个名字", false);
        service.update(id, form);

        assertEquals("改个名字", service.detail(id).getNameSnapshot());
    }

    @Test
    @DisplayName("删除后可以重新添加同一门课——active_unique 不占用组合键")
    void canRecreateAfterDelete() {
        Long project = project("一级建造师");
        Long year = year(project, 2026);
        Long subject = subject(project, "建设工程经济");

        Long first = service.create(dto(year, subject, "第一次", false));
        service.delete(first);
        assertThrows(BizException.class, () -> service.detail(first), "删除后查不到");

        Long second = service.create(dto(year, subject, "重新添加", false));
        assertNotNull(second);
        assertEquals("重新添加", service.detail(second).getNameSnapshot());

        // 再删再加，验证允许多条历史
        service.delete(second);
        assertNotNull(service.create(dto(year, subject, "第三次", false)));

        Integer history = jdbc.queryForObject(
                "SELECT COUNT(*) FROM exam_year_subject WHERE project_year_id = ? AND subject_id = ?",
                Integer.class, year, subject);
        assertEquals(3, history, "三条历史都应保留在表中");
    }

    @Test
    @DisplayName("并发绕过预检时，数据库唯一索引兜底")
    void databaseIndexIsFinalGuard() {
        Long project = project("一级建造师");
        Long year = year(project, 2026);
        Long subject = subject(project, "建设工程经济");
        service.create(dto(year, subject, "第一条", false));

        // 模拟两个请求同时通过预检：绕过 Service 直接插
        com.certilearn.exam.entity.ExamYearSubject direct = new com.certilearn.exam.entity.ExamYearSubject();
        direct.setProjectYearId(year);
        direct.setSubjectId(subject);
        direct.setNameSnapshot("绕过预检");
        direct.setSort(0);
        direct.setIsSpecialty(false);
        direct.setStatus("ENABLED");

        assertThrows(DuplicateKeyException.class,
                () -> examYearSubjectMapper.insert(direct),
                "uk_year_subject 应拦住绕过预检的重复插入");
    }

    // =====================================================================
    // 引用保护
    // =====================================================================

    @Test
    @DisplayName("挂了专业方向后不能删除，提示原因")
    void cannotDeleteWhenReferencedBySpecialty() {
        Long project = project("一级建造师");
        Long year = year(project, 2026);
        Long subject = subject(project, "专业工程管理与实务");
        Long id = service.create(dto(year, subject, "专业实务", true));

        assertEquals(0, jdbc.queryForObject(
                "SELECT COUNT(*) FROM exam_specialty WHERE year_subject_id = ?", Integer.class, id));

        jdbc.update("""
                INSERT INTO exam_specialty (id, year_subject_id, name, code, status)
                VALUES (?, ?, '建筑工程', 'BUILDING', 'ENABLED')
                """, Math.abs(UUID.randomUUID().getMostSignificantBits()), id);

        BizException e = assertThrows(BizException.class, () -> service.delete(id));
        assertEquals(409, e.getCode());
        assertTrue(e.getMessage().contains("专业"), "提示应说明原因，实际：" + e.getMessage());
        assertNotNull(service.detail(id), "拒绝后记录仍应存在");
    }

    @Test
    @DisplayName("专业已被逻辑删除时，不再阻止删除年度科目")
    void deletedSpecialtyDoesNotBlockDelete() {
        Long project = project("一级建造师");
        Long year = year(project, 2026);
        Long subject = subject(project, "专业工程管理与实务");
        Long id = service.create(dto(year, subject, "专业实务", true));

        jdbc.update("""
                INSERT INTO exam_specialty (id, year_subject_id, name, code, status, deleted)
                VALUES (?, ?, '市政公用工程', 'MUNICIPAL', 'ENABLED', 1)
                """, Math.abs(UUID.randomUUID().getMostSignificantBits()), id);

        service.delete(id);
        assertThrows(BizException.class, () -> service.detail(id));
    }

    // =====================================================================
    // 分类变更校验：有专业方向时不能改成公共科目
    // =====================================================================

    @Test
    @DisplayName("挂了专业方向后不能改成公共科目，提示原因")
    void cannotDowngradeToPublicWhenSpecialtyExists() {
        Long project = project("一级建造师");
        Long year = year(project, 2026);
        Long subject = subject(project, "专业工程管理与实务");
        Long id = service.create(dto(year, subject, "专业实务", true));

        jdbc.update("""
                INSERT INTO exam_specialty (id, year_subject_id, name, code, status)
                VALUES (?, ?, '建筑工程', 'BUILDING', 'ENABLED')
                """, Math.abs(UUID.randomUUID().getMostSignificantBits()), id);

        // 把分类从专业科目改成公共科目
        ExamYearSubjectSaveDTO toPublic = dto(year, subject, "专业实务", false);

        BizException e = assertThrows(BizException.class, () -> service.update(id, toPublic));
        assertEquals(409, e.getCode());
        assertTrue(e.getMessage().contains("专业方向"), "提示应说明原因，实际：" + e.getMessage());

        // 拒绝后分类必须还是专业科目，不能被改掉一半
        assertEquals(Boolean.TRUE, service.detail(id).getIsSpecialty(),
                "校验失败时不应写入任何改动");
    }

    @Test
    @DisplayName("专业已被逻辑删除时，允许改成公共科目")
    void deletedSpecialtyDoesNotBlockDowngrade() {
        Long project = project("一级建造师");
        Long year = year(project, 2026);
        Long subject = subject(project, "专业工程管理与实务");
        Long id = service.create(dto(year, subject, "专业实务", true));

        // deleted = 1：历史数据不占约束，和 delete() 的口径保持一致
        jdbc.update("""
                INSERT INTO exam_specialty (id, year_subject_id, name, code, status, deleted)
                VALUES (?, ?, '市政公用工程', 'MUNICIPAL', 'ENABLED', 1)
                """, Math.abs(UUID.randomUUID().getMostSignificantBits()), id);

        service.update(id, dto(year, subject, "专业实务", false));
        assertEquals(Boolean.FALSE, service.detail(id).getIsSpecialty());
    }

    @Test
    @DisplayName("没有专业方向时，可以在专业科目与公共科目之间切换")
    void canToggleSpecialtyWhenNoSpecialtyExists() {
        Long project = project("一级建造师");
        Long year = year(project, 2026);
        Long subject = subject(project, "建设工程法规");
        Long id = service.create(dto(year, subject, "法规", false));

        // 公共 → 专业：允许，这正是运营纠正分类错误的路径
        service.update(id, dto(year, subject, "法规", true));
        assertEquals(Boolean.TRUE, service.detail(id).getIsSpecialty());

        // 专业 → 公共：没有专业挂着，同样允许
        service.update(id, dto(year, subject, "法规", false));
        assertEquals(Boolean.FALSE, service.detail(id).getIsSpecialty());
    }

    // =====================================================================
    // 查询与筛选
    // =====================================================================

    @Test
    @DisplayName("列表：按年度下钻，按 sort 排序，带出项目名与科目名")
    void pageByYear() {
        Long project = project("一级建造师");
        Long year = year(project, 2026);
        Long s1 = subject(project, "建设工程经济");
        Long s2 = subject(project, "建设工程法规");

        service.create(dto(year, s1, "经济", false));
        ExamYearSubjectSaveDTO second = dto(year, s2, "法规", false);
        second.setSort(5);
        service.create(second);

        ExamYearSubjectQuery query = new ExamYearSubjectQuery();
        query.setProjectYearId(year);
        PageResult<ExamYearSubjectAdminVO> page = service.page(query);

        assertEquals(2L, page.getTotal());
        assertEquals("经济", page.getList().get(0).getNameSnapshot(), "sort 默认 0 排前面");
        assertEquals("法规", page.getList().get(1).getNameSnapshot());
        assertEquals("一级建造师", page.getList().get(0).getProjectName());
        assertEquals("建设工程经济", page.getList().get(0).getSubjectName());
    }

    @Test
    @DisplayName("列表：按科目反查被哪些年度开过")
    void pageBySubject() {
        Long project = project("一级建造师");
        Long subject = subject(project, "建设工程经济");
        Long y2025 = year(project, 2025);
        Long y2026 = year(project, 2026);
        service.create(dto(y2025, subject, "2025版", false));
        service.create(dto(y2026, subject, "2026版", false));

        ExamYearSubjectQuery query = new ExamYearSubjectQuery();
        query.setSubjectId(subject);
        PageResult<ExamYearSubjectAdminVO> page = service.page(query);

        assertEquals(2L, page.getTotal());
        assertEquals(2025, page.getList().get(0).getExamYear());
        assertEquals(2026, page.getList().get(1).getExamYear());
    }

    @Test
    @DisplayName("列表：按分类筛选，true 只要专业课，false 只要公共课")
    void pageBySpecialty() {
        Long project = project("一级建造师");
        Long year = year(project, 2026);
        service.create(dto(year, subject(project, "公共课"), "公共课", false));
        service.create(dto(year, subject(project, "专业课"), "专业课", true));

        ExamYearSubjectQuery special = new ExamYearSubjectQuery();
        special.setProjectYearId(year);
        special.setIsSpecialty(true);
        assertEquals(1L, service.page(special).getTotal());
        assertEquals("专业科目", service.page(special).getList().get(0).getSpecialtyLabel());

        ExamYearSubjectQuery pub = new ExamYearSubjectQuery();
        pub.setProjectYearId(year);
        pub.setIsSpecialty(false);
        assertEquals(1L, service.page(pub).getTotal());
        assertEquals("公共科目", service.page(pub).getList().get(0).getSpecialtyLabel());
    }

    @Test
    @DisplayName("列表：关键字只搜快照名，不搜基础科目当前名")
    void pageByKeywordSearchesSnapshot() {
        Long project = project("一级建造师");
        Long year = year(project, 2026);
        Long subject = subject(project, "建设工程经济");
        // 用随机 token 做快照名，避免撞上开发库里可能存在的真实数据
        String token = "SN" + UUID.randomUUID().toString().substring(0, 8);
        service.create(dto(year, subject, token + "旧叫法", false));

        // 限定年度，避免全局搜索受其他数据干扰
        ExamYearSubjectQuery bySnapshot = new ExamYearSubjectQuery();
        bySnapshot.setProjectYearId(year);
        bySnapshot.setKeyword(token);
        assertEquals(1L, service.page(bySnapshot).getTotal());

        ExamYearSubjectQuery bySubjectName = new ExamYearSubjectQuery();
        bySubjectName.setProjectYearId(year);
        bySubjectName.setKeyword("建设工程经济");
        assertEquals(0L, service.page(bySubjectName).getTotal(),
                "科目当前名在另一张表，本查询不跨表搜");
    }

    // =====================================================================
    // 校验与边界
    // =====================================================================

    @Test
    @DisplayName("年度不存在抛 404，科目不存在抛 404")
    void rejectMissingParents() {
        Long project = project("一级建造师");
        Long year = year(project, 2026);
        Long subject = subject(project, "建设工程经济");

        assertEquals(404, assertThrows(BizException.class,
                () -> service.create(dto(1L, subject, "x", false))).getCode());
        assertEquals(404, assertThrows(BizException.class,
                () -> service.create(dto(year, 1L, "x", false))).getCode());
    }

    @Test
    @DisplayName("已删除的年度不能被选为归属")
    void rejectDeletedYear() {
        Long project = project("一级建造师");
        Long year = year(project, 2026);
        Long subject = subject(project, "建设工程经济");
        jdbc.update("UPDATE exam_project_year SET deleted = 1 WHERE id = ?", year);

        assertEquals(404, assertThrows(BizException.class,
                () -> service.create(dto(year, subject, "x", false))).getCode());
    }

    @Test
    @DisplayName("状态取值非法抛 400（新建与筛选都拦）")
    void rejectInvalidStatus() {
        Long project = project("一级建造师");
        Long year = year(project, 2026);
        Long subject = subject(project, "建设工程经济");

        ExamYearSubjectSaveDTO form = dto(year, subject, "x", false);
        form.setStatus("VIEWABLE");
        assertEquals(400, assertThrows(BizException.class,
                () -> service.create(form)).getCode());

        ExamYearSubjectQuery query = new ExamYearSubjectQuery();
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
        Long project = project("一级建造师");
        Long year = year(project, 2026);
        Long subject = subject(project, "建设工程经济");
        Long idA = service.create(dto(year, subject, "原名", false));

        ExamYearSubjectSaveDTO tamper = dto(year, subject, "被篡改的名字", false);
        tamper.setId(999L);
        service.update(idA, tamper);

        assertEquals("被篡改的名字", service.detail(idA).getNameSnapshot(),
                "应修改路径上的记录");
    }

    @Test
    @DisplayName("修改：description 传 null 会清空（全量提交语义）")
    void updateClearsDescription() {
        Long project = project("一级建造师");
        Long year = year(project, 2026);
        Long subject = subject(project, "建设工程经济");
        ExamYearSubjectSaveDTO form = dto(year, subject, "科目", false);
        form.setDescription("原说明");
        Long id = service.create(form);

        service.update(id, dto(year, subject, "科目", false));

        assertNull(service.detail(id).getDescription(),
                "PUT 全量语义下，不传 description 就是清空");
    }

    // =====================================================================
    // 工具方法
    // =====================================================================

    @Autowired
    private com.certilearn.exam.mapper.ExamYearSubjectMapper examYearSubjectMapper;

    private Long project(String name) {
        Long id = Math.abs(UUID.randomUUID().getMostSignificantBits());
        jdbc.update("""
                INSERT INTO exam_project (id, name, code, sort, status)
                VALUES (?, ?, ?, 0, 'ENABLED')
                """, id, name, "P-" + id);
        return id;
    }

    private Long year(Long projectId, int examYear) {
        Long id = Math.abs(UUID.randomUUID().getMostSignificantBits());
        jdbc.update("""
                INSERT INTO exam_project_year (id, project_id, exam_year, enrollment_status, display_status)
                VALUES (?, ?, ?, 'NOT_STARTED', 'ENABLED')
                """, id, projectId, examYear);
        return id;
    }

    private Long subject(Long projectId, String name) {
        Long id = Math.abs(UUID.randomUUID().getMostSignificantBits());
        jdbc.update("""
                INSERT INTO exam_subject (id, project_id, name, status)
                VALUES (?, ?, ?, 'ENABLED')
                """, id, projectId, name);
        return id;
    }

    private ExamYearSubjectSaveDTO dto(Long yearId, Long subjectId, String snapshot, boolean specialty) {
        ExamYearSubjectSaveDTO form = new ExamYearSubjectSaveDTO();
        form.setProjectYearId(yearId);
        form.setSubjectId(subjectId);
        form.setNameSnapshot(snapshot);
        form.setSort(0);
        form.setIsSpecialty(specialty);
        form.setStatus("ENABLED");
        return form;
    }
}
