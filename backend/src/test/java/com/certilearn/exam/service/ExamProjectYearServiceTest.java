package com.certilearn.exam.service;

import com.certilearn.common.exception.BizException;
import com.certilearn.common.result.PageResult;
import com.certilearn.exam.dto.ExamProjectSaveDTO;
import com.certilearn.exam.dto.ExamProjectYearQuery;
import com.certilearn.exam.dto.ExamProjectYearSaveDTO;
import com.certilearn.exam.entity.ExamProjectYear;
import com.certilearn.exam.mapper.ExamProjectYearMapper;
import com.certilearn.exam.vo.admin.ExamProjectYearAdminVO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 真实 MySQL 集成测试；事务回滚，不假装已经验证了用户权限。 */
@SpringBootTest
@Transactional
class ExamProjectYearServiceTest {

    @Autowired
    private ExamProjectYearService service;
    @Autowired
    private ExamProjectService projects;
    @Autowired
    private ExamProjectYearMapper mapper;
    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void crudReturnsJoinedFieldsAndUsesPathId() {
        Long project = project("详情项目", null, 2026);
        ExamProjectYearSaveDTO dto = dto(project, 2026);
        dto.setId(1L);
        Long id = service.create(dto);
        Long other = service.create(dto(project, 2025));
        assertNotEquals(1L, id);

        ExamProjectYearAdminVO vo = service.detail(id);
        assertEquals("详情项目", vo.getProjectName());
        assertNotNull(vo.getProjectCode());
        assertTrue(vo.getIsMainYear());
        assertEquals("未开始", vo.getEnrollmentStatusLabel());
        assertNotNull(vo.getCreatedAt());

        dto.setId(other);
        dto.setDescription("只更新路径指定的年度");
        service.update(id, dto);
        assertEquals(dto.getDescription(), service.detail(id).getDescription());
        assertNull(service.detail(other).getDescription());
        service.delete(id);
        assertCode(404, () -> service.detail(id));
        assertCode(404, () -> service.delete(id));
    }

    @Test
    void sameYearAllowedAcrossProjectsButNotWithinProject() {
        Long a = project("项目A", null, null);
        Long b = project("项目B", null, null);
        service.create(dto(a, 2026));
        assertNotNull(service.create(dto(b, 2026)));
        assertCode(409, () -> service.create(dto(a, 2026)));
    }

    @Test
    void updateExcludesSelfButRejectsAnotherActiveYear() {
        Long project = project("修改查重", null, null);
        Long id = service.create(dto(project, 2026));
        service.create(dto(project, 2025));
        service.update(id, dto(project, 2026));
        assertCode(409, () -> service.update(id, dto(project, 2025)));
        assertEquals(2026, service.detail(id).getExamYear());
    }

    @Test
    void descriptionCanBeClearedWithNullOrEmptyString() {
        Long project = project("清空说明", null, null);
        ExamProjectYearSaveDTO form = dto(project, 2026);
        form.setDescription("原说明");
        Long id = service.create(form);
        form.setDescription(null);
        service.update(id, form);
        assertNull(service.detail(id).getDescription());
        form.setDescription("");
        service.update(id, form);
        assertEquals("", service.detail(id).getDescription());
    }

    @Test
    void pageSupportsCrossProjectPaginationAndStableOrder() {
        String keyword = token();
        Long a = project(keyword + "A", null, null);
        Long b = project(keyword + "B", null, null);
        Long a2026 = service.create(dto(a, 2026));
        Long b2026 = service.create(dto(b, 2026));
        service.create(dto(a, 2025));
        ExamProjectYearQuery query = new ExamProjectYearQuery();
        query.setKeyword(keyword);
        query.setPageSize(2L);

        PageResult<ExamProjectYearAdminVO> first = service.page(query);
        assertEquals(3L, first.getTotal());
        assertEquals(2, first.getList().size());
        assertEquals(1L, first.getPageNum());
        assertEquals(2L, first.getPageSize());
        assertEquals(Math.max(a2026, b2026), first.getList().get(0).getId());
        assertEquals(2026, first.getList().get(1).getExamYear());
        assertNotNull(first.getList().get(0).getProjectName());
        assertNotNull(first.getList().get(0).getProjectCode());

        query.setPageNum(2L);
        PageResult<ExamProjectYearAdminVO> second = service.page(query);
        assertEquals(3L, second.getTotal());
        assertEquals(1, second.getList().size());
        assertEquals(2025, second.getList().get(0).getExamYear());
    }

    @Test
    void filtersCombineWithKeywordOrAndTrimWhitespace() {
        String keyword = token();
        Long a = project(keyword, null, null);
        Long b = project("编码匹配", keyword + "-CODE", null);
        Long wanted = service.create(dto(a, 2026));
        service.create(dto(a, 2025));
        service.create(dto(b, 2026));
        ExamProjectYearSaveDTO hidden = dto(a, 2027);
        hidden.setEnrollmentStatus("FINISHED");
        hidden.setDisplayStatus("DISABLED");
        service.create(hidden);

        ExamProjectYearQuery query = new ExamProjectYearQuery();
        query.setKeyword("  " + keyword + "  ");
        query.setEnrollmentStatus("  ");
        query.setDisplayStatus("");
        assertEquals(4L, service.page(query).getTotal(), "项目名和编码都能匹配");
        query.setProjectId(a);
        query.setExamYear(2026);
        query.setEnrollmentStatus("NOT_STARTED");
        query.setDisplayStatus("ENABLED");
        PageResult<ExamProjectYearAdminVO> result = service.page(query);
        assertEquals(1L, result.getTotal());
        assertEquals(wanted, result.getList().get(0).getId());
    }

    @Test
    void deletedYearIsExcludedFromJoinedPageAndCount() {
        Long project = project("隐藏已删年度", null, null);
        Long id = service.create(dto(project, 2026));
        service.delete(id);
        assertEquals(0L, service.page(query(project)).getTotal());
        assertTrue(service.page(query(project)).getList().isEmpty());
    }

    @Test
    void missingProjectFilterReturnsEmptyPageRatherThan404() {
        assertEquals(0L, service.page(query(1L)).getTotal());
    }

    @Test
    void deletedParentLeavesYearVisibleWithNullProjectFields() {
        Long project = project("历史项目", null, null);
        Long id = service.create(dto(project, 2026));
        projects.delete(project);
        ExamProjectYearAdminVO detail = service.detail(id);
        assertNull(detail.getProjectName());
        assertNull(detail.getProjectCode());
        assertFalse(detail.getIsMainYear());

        PageResult<ExamProjectYearAdminVO> page = service.page(query(project));
        assertEquals(1L, page.getTotal());
        assertEquals(id, page.getList().get(0).getId());
        assertNull(page.getList().get(0).getProjectName());
        assertFalse(page.getList().get(0).getIsMainYear());
    }

    @Test
    void createRejectsMissingOrDeletedProject() {
        assertCode(404, () -> service.create(dto(1L, 2026)));
        Long project = project("已删项目", null, null);
        projects.delete(project);
        assertCode(404, () -> service.create(dto(project, 2026)));
    }

    @Test
    void updateRejectsMissingTargetAndMissingProject() {
        Long project = project("更新不存在", null, null);
        assertCode(404, () -> service.update(1L, dto(project, 2026)));
        Long id = service.create(dto(project, 2026));
        assertCode(404, () -> service.update(id, dto(1L, 2026)));
        assertEquals(project, service.detail(id).getProjectId());
    }

    @Test
    void moveWithoutSubjectAllowedButTargetYearMustBeUnique() {
        Long a = project("来源", null, null);
        Long b = project("目标", null, null);
        Long id = service.create(dto(a, 2026));
        service.create(dto(b, 2025));
        assertCode(409, () -> service.update(id, dto(b, 2025)));
        service.update(id, dto(b, 2026));
        assertEquals(b, service.detail(id).getProjectId());
    }

    @Test
    void activeSubjectBlocksMoveAndDeleteButAllowsOrdinaryEdit() {
        Long a = project("关联来源", null, null);
        Long b = project("关联目标", null, null);
        Long id = service.create(dto(a, 2026));
        subject(a, id, false);

        assertCode(409, () -> service.update(id, dto(b, 2026)));
        assertCode(409, () -> service.delete(id));
        assertEquals(a, service.detail(id).getProjectId());
        ExamProjectYearSaveDTO form = dto(a, 2026);
        form.setDescription("同项目允许编辑");
        service.update(id, form);
        assertEquals(form.getDescription(), service.detail(id).getDescription());
    }

    @Test
    void logicallyDeletedSubjectDoesNotBlockMoveOrDelete() {
        Long a = project("历史关联", null, null);
        Long b = project("新归属", null, null);
        Long id = service.create(dto(a, 2026));
        subject(a, id, true);
        service.update(id, dto(b, 2026));
        service.delete(id);
        assertCode(404, () -> service.detail(id));
    }

    @Test
    void repeatedDeleteAndRecreateRetainsAllHistory() {
        Long project = project("多次重建", null, null);
        Long first = service.create(dto(project, 2026));
        service.delete(first);
        Long second = service.create(dto(project, 2026));
        service.delete(second);
        Long third = service.create(dto(project, 2026));
        assertNotEquals(first, second);
        assertNotEquals(second, third);
        assertEquals(3, jdbc.queryForObject(
                "SELECT COUNT(*) FROM exam_project_year WHERE project_id = ?", Integer.class, project));
        assertEquals(2, jdbc.queryForObject(
                "SELECT COUNT(*) FROM exam_project_year WHERE project_id = ? AND deleted = 1",
                Integer.class, project));
        assertEquals(1L, service.page(query(project)).getTotal());
        assertEquals(third, service.page(query(project)).getList().get(0).getId());
    }

    @Test
    void databaseRejectsDuplicateActiveYearEvenWhenServicePrecheckIsBypassed() {
        Long project = project("数据库兜底", null, null);
        service.create(dto(project, 2026));
        ExamProjectYear duplicate = new ExamProjectYear();
        duplicate.setProjectId(project);
        duplicate.setExamYear(2026);
        duplicate.setEnrollmentStatus("NOT_STARTED");
        duplicate.setDisplayStatus("ENABLED");
        assertThrows(DuplicateKeyException.class, () -> mapper.insert(duplicate));
    }

    @Test
    void invalidStatusRejectedOnWritesAndFilters() {
        Long project = project("枚举校验", null, null);
        ExamProjectYearSaveDTO form = dto(project, 2026);
        form.setEnrollmentStatus("TYPO");
        assertCode(400, () -> service.create(form));
        form.setEnrollmentStatus("NOT_STARTED");
        form.setDisplayStatus("TYPO");
        assertCode(400, () -> service.create(form));
        ExamProjectYearQuery query = query(project);
        query.setDisplayStatus("TYPO");
        assertCode(400, () -> service.page(query));
        query.setDisplayStatus(null);
        query.setEnrollmentStatus("TYPO");
        assertCode(400, () -> service.page(query));
    }

    @Test
    void marketingYearDoesNotRequireAnnualRecordAndIsNotMutatedByDeletion() {
        Long project = project("营销年份独立", null, 2030);
        Long id = service.create(dto(project, 2026));
        assertFalse(service.detail(id).getIsMainYear());
        Long main = service.create(dto(project, 2030));
        assertTrue(service.detail(main).getIsMainYear());
        service.delete(main);
        assertEquals(2030, projects.detail(project).getMainYear());
    }

    private Long project(String name, String code, Integer mainYear) {
        ExamProjectSaveDTO form = new ExamProjectSaveDTO();
        form.setName(name);
        form.setCode(code == null ? token() : code);
        form.setMainYear(mainYear);
        form.setSort(0);
        form.setStatus("ENABLED");
        return projects.create(form);
    }

    private ExamProjectYearSaveDTO dto(Long project, int year) {
        ExamProjectYearSaveDTO form = new ExamProjectYearSaveDTO();
        form.setProjectId(project);
        form.setExamYear(year);
        form.setEnrollmentStatus("NOT_STARTED");
        form.setDisplayStatus("ENABLED");
        return form;
    }

    private ExamProjectYearQuery query(Long project) {
        ExamProjectYearQuery query = new ExamProjectYearQuery();
        query.setProjectId(project);
        return query;
    }

    private void subject(Long project, Long year, boolean deleted) {
        jdbc.update("INSERT INTO exam_subject (id, project_id, name) VALUES (?, ?, ?)", year, project, "测试科目");
        jdbc.update("""
                INSERT INTO exam_year_subject (id, project_year_id, subject_id, name_snapshot, deleted)
                VALUES (?, ?, ?, ?, ?)
                """, year, year, year, "年度科目快照", deleted ? 1 : 0);
    }

    private String token() {
        return "YR-" + UUID.randomUUID().toString().substring(0, 12);
    }

    private void assertCode(int code, org.junit.jupiter.api.function.Executable action) {
        assertEquals(code, assertThrows(BizException.class, action).getCode());
    }
}
