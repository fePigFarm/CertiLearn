package com.certilearn.exam.service;

import com.certilearn.common.exception.BizException;
import com.certilearn.common.result.PageResult;
import com.certilearn.exam.dto.ExamProjectSaveDTO;
import com.certilearn.exam.dto.ExamSubjectQuery;
import com.certilearn.exam.dto.ExamSubjectSaveDTO;
import com.certilearn.exam.entity.ExamSubject;
import com.certilearn.exam.mapper.ExamSubjectMapper;
import com.certilearn.exam.vo.admin.ExamSubjectAdminVO;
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
 * {@link ExamSubjectService} 集成测试（真实 MySQL，事务回滚）。
 *
 * <p>重点覆盖三块：</p>
 * <ol>
 *   <li><b>关联补查</b>：列表的项目名确实被填上，且一页多条只涉及几次查询</li>
 *   <li><b>复合唯一</b>：同项目内编码不能重复，不同项目可以相同</li>
 *   <li><b>引用保护</b>：被年度科目引用后不能换项目、不能删除</li>
 * </ol>
 */
@SpringBootTest
@Transactional
class ExamSubjectServiceTest {

    @Autowired
    private ExamSubjectService examSubjectService;
    @Autowired
    private ExamProjectService examProjectService;
    @Autowired
    private ExamSubjectMapper examSubjectMapper;
    @Autowired
    private JdbcTemplate jdbc;

    // =====================================================================
    // 查询与关联补查
    // =====================================================================

    @Test
    @DisplayName("详情：返回所属项目名称与编码")
    void detailIncludesProjectInfo() {
        Long projectId = createProject("一级建造师");
        Long id = examSubjectService.create(dto(projectId, "建设工程经济", "JZJJ"));

        ExamSubjectAdminVO vo = examSubjectService.detail(id);
        assertEquals("建设工程经济", vo.getName());
        assertEquals("JZJJ", vo.getCode());
        assertEquals(projectId, vo.getProjectId());
        assertNotNull(vo.getProjectName(), "详情应补上项目名称");
        assertNotNull(vo.getProjectCode());
        assertNotNull(vo.getCreatedAt());
    }

    @Test
    @DisplayName("列表：多条科目分属不同项目时，每条都补上正确的项目名")
    void pageFillsProjectNameForEachRow() {
        Long projectA = createProject("项目A");
        Long projectB = createProject("项目B");
        // 用随机 token 隔离本次测试的数据，避免撞上开发库里已有的真实科目。
        // 本方法断言的是"绝对条数"，若关键字过于宽泛（如"科目"），
        // 开发库中任何含该词的数据都会让断言失败。
        String token = "FL" + java.util.UUID.randomUUID().toString().substring(0, 8);
        examSubjectService.create(dto(projectA, token + "-A1", "A1-" + token));
        examSubjectService.create(dto(projectA, token + "-A2", "A2-" + token));
        examSubjectService.create(dto(projectB, token + "-B1", "B1-" + token));

        ExamSubjectQuery query = new ExamSubjectQuery();
        query.setKeyword(token);
        PageResult<ExamSubjectAdminVO> page = examSubjectService.page(query);

        assertEquals(3L, page.getTotal());
        for (ExamSubjectAdminVO vo : page.getList()) {
            assertNotNull(vo.getProjectName(), "每行都应带项目名，不能因为批量补查漏填");
            if (vo.getName().startsWith(token + "-A")) {
                assertEquals("项目A", vo.getProjectName());
            } else {
                assertEquals("项目B", vo.getProjectName());
            }
        }
    }

    @Test
    @DisplayName("列表：空结果时不去查项目，返回空页")
    void pageEmptyResult() {
        ExamSubjectQuery query = new ExamSubjectQuery();
        query.setKeyword("不存在的关键字-" + UUID.randomUUID());

        PageResult<ExamSubjectAdminVO> page = examSubjectService.page(query);
        assertEquals(0L, page.getTotal());
        assertTrue(page.getList().isEmpty());
    }

    @Test
    @DisplayName("列表：关键字匹配名称或编码，且项目条件不被 OR 绕过")
    void pageKeywordAndProjectFilter() {
        Long projectA = createProject("项目A");
        Long projectB = createProject("项目B");
        // 用随机后缀做关键字，避免撞上开发库里已有的真实科目
        // （开发库可能有人通过前端手工建过"建设工程经济"这类数据）
        String token = "JT" + java.util.UUID.randomUUID().toString().substring(0, 8);
        examSubjectService.create(dto(projectA, token + "经济", "JZJJ-" + token));
        examSubjectService.create(dto(projectB, "工程" + token + "经济", "JJ2-" + token));

        ExamSubjectQuery byName = new ExamSubjectQuery();
        byName.setKeyword(token);
        assertEquals(2L, examSubjectService.page(byName).getTotal(),
                "两条都含 token，应都命中");

        ExamSubjectQuery byCode = new ExamSubjectQuery();
        byCode.setKeyword("JZJJ-" + token);
        assertEquals(1L, examSubjectService.page(byCode).getTotal());

        // 关键：加项目条件后，只应剩本项目的那条
        ExamSubjectQuery scoped = new ExamSubjectQuery();
        scoped.setKeyword(token);
        scoped.setProjectId(projectA);
        PageResult<ExamSubjectAdminVO> result = examSubjectService.page(scoped);
        assertEquals(1L, result.getTotal(), "项目条件必须与关键字 OR 分组正确组合");
        assertEquals(token + "经济", result.getList().get(0).getName());
    }

    @Test
    @DisplayName("列表：按状态筛选；空白状态视为不筛选")
    void pageStatusFilter() {
        Long projectId = createProject("状态筛选");
        ExamSubjectSaveDTO enabled = dto(projectId, "启用科目", "E1");
        examSubjectService.create(enabled);
        ExamSubjectSaveDTO disabled = dto(projectId, "停用科目", "D1");
        disabled.setStatus("DISABLED");
        examSubjectService.create(disabled);

        ExamSubjectQuery byStatus = new ExamSubjectQuery();
        byStatus.setProjectId(projectId);
        byStatus.setStatus("DISABLED");
        assertEquals(1L, examSubjectService.page(byStatus).getTotal());

        ExamSubjectQuery blank = new ExamSubjectQuery();
        blank.setProjectId(projectId);
        blank.setStatus("   ");
        assertEquals(2L, examSubjectService.page(blank).getTotal(),
                "空白状态应被当作「不筛选」");
    }

    // =====================================================================
    // 复合唯一
    // =====================================================================

    @Test
    @DisplayName("同项目内编码重复抛 409")
    void duplicateCodeInSameProjectRejected() {
        Long projectId = createProject("查重项目");
        examSubjectService.create(dto(projectId, "科目A", "DUP"));

        BizException e = assertThrows(BizException.class,
                () -> examSubjectService.create(dto(projectId, "科目B", "DUP")));
        assertEquals(409, e.getCode());
        assertTrue(e.getMessage().contains("DUP"));
    }

    @Test
    @DisplayName("不同项目可以有相同编码——复合唯一键语义")
    void sameCodeAllowedAcrossProjects() {
        Long projectA = createProject("项目A");
        Long projectB = createProject("项目B");

        assertNotNull(examSubjectService.create(dto(projectA, "科目", "SAME")));
        assertNotNull(examSubjectService.create(dto(projectB, "科目", "SAME")),
                "唯一键包含 project_id，不同项目应允许同编码");
    }

    @Test
    @DisplayName("编码为空时不校验唯一性，允许同项目多条")
    void nullCodeAllowsDuplicates() {
        Long projectId = createProject("无编码项目");
        assertNotNull(examSubjectService.create(dto(projectId, "科目1", null)));
        assertNotNull(examSubjectService.create(dto(projectId, "科目2", null)));
    }

    @Test
    @DisplayName("修改时排除自身：编码不变也能保存")
    void updateSameCodeAllowed() {
        Long projectId = createProject("自身排除");
        Long id = examSubjectService.create(dto(projectId, "科目", "SELF"));

        ExamSubjectSaveDTO form = dto(projectId, "科目改名", "SELF");
        examSubjectService.update(id, form);

        assertEquals("科目改名", examSubjectService.detail(id).getName());
    }

    @Test
    @DisplayName("修改成他人编码抛 409")
    void updateToOthersCodeRejected() {
        Long projectId = createProject("改编码");
        examSubjectService.create(dto(projectId, "科目A", "CODE-A"));
        Long idB = examSubjectService.create(dto(projectId, "科目B", "CODE-B"));

        BizException e = assertThrows(BizException.class,
                () -> examSubjectService.update(idB, dto(projectId, "科目B", "CODE-A")));
        assertEquals(409, e.getCode());
    }

    // =====================================================================
    // 引用保护（本模块核心）
    // =====================================================================

    @Test
    @DisplayName("被年度科目引用后，不能换项目（409），但仍可改同项目下的其他字段")
    void referencedSubjectCannotChangeProject() {
        Long projectA = createProject("来源项目");
        Long projectB = createProject("目标项目");
        Long subjectId = examSubjectService.create(dto(projectA, "建设工程经济", "REF"));

        Long yearId = insertYear(projectA, 2026);
        insertYearSubject(yearId, subjectId, false);

        // 换项目被拒
        BizException e = assertThrows(BizException.class,
                () -> examSubjectService.update(subjectId, dto(projectB, "建设工程经济", "REF")));
        assertEquals(409, e.getCode());
        assertTrue(e.getMessage().contains("引用"));
        assertEquals(projectA, examSubjectService.detail(subjectId).getProjectId(),
                "拒绝后归属不应改变");

        // 同项目下改名仍然允许
        examSubjectService.update(subjectId, dto(projectA, "建设工程经济（改名）", "REF"));
        assertEquals("建设工程经济（改名）", examSubjectService.detail(subjectId).getName());
    }

    @Test
    @DisplayName("未被引用时可以换项目")
    void unreferencedSubjectCanChangeProject() {
        Long projectA = createProject("项目A");
        Long projectB = createProject("项目B");
        Long subjectId = examSubjectService.create(dto(projectA, "科目", "MOVE"));

        examSubjectService.update(subjectId, dto(projectB, "科目", "MOVE"));
        assertEquals(projectB, examSubjectService.detail(subjectId).getProjectId());
    }

    @Test
    @DisplayName("已删除的年度科目不阻止换项目")
    void deletedYearSubjectDoesNotBlock() {
        Long projectA = createProject("项目A");
        Long projectB = createProject("项目B");
        Long subjectId = examSubjectService.create(dto(projectA, "科目", "DELREF"));

        Long yearId = insertYear(projectA, 2026);
        insertYearSubject(yearId, subjectId, true);   // deleted = 1

        examSubjectService.update(subjectId, dto(projectB, "科目", "DELREF"));
        assertEquals(projectB, examSubjectService.detail(subjectId).getProjectId(),
                "已删除的关联不构成业务约束");
    }

    @Test
    @DisplayName("被引用时不能删除，未被引用时可以")
    void deleteBlockedWhenReferenced() {
        Long projectId = createProject("删除保护");
        Long referenced = examSubjectService.create(dto(projectId, "被引用", "D-REF"));
        Long free = examSubjectService.create(dto(projectId, "未引用", "D-FREE"));

        Long yearId = insertYear(projectId, 2026);
        insertYearSubject(yearId, referenced, false);

        BizException e = assertThrows(BizException.class,
                () -> examSubjectService.delete(referenced));
        assertEquals(409, e.getCode());
        assertNotNull(examSubjectService.detail(referenced), "拒绝后记录仍应存在");

        examSubjectService.delete(free);
        assertThrows(BizException.class, () -> examSubjectService.detail(free));
    }

    // =====================================================================
    // 校验与边界
    // =====================================================================

    @Test
    @DisplayName("项目不存在时新建抛 404，不产生孤儿科目")
    void createRejectsMissingProject() {
        BizException e = assertThrows(BizException.class,
                () -> examSubjectService.create(dto(1L, "科目", "NF")));
        assertEquals(404, e.getCode());
        assertEquals("考试项目不存在", e.getMessage());
    }

    @Test
    @DisplayName("已删除的项目不能被选为归属")
    void createRejectsDeletedProject() {
        Long projectId = createProject("将被删除");
        examProjectService.delete(projectId);

        BizException e = assertThrows(BizException.class,
                () -> examSubjectService.create(dto(projectId, "科目", "DELP")));
        assertEquals(404, e.getCode());
    }

    @Test
    @DisplayName("状态取值非法抛 400（新建与筛选都拦）")
    void invalidStatusRejected() {
        Long projectId = createProject("状态校验");
        ExamSubjectSaveDTO form = dto(projectId, "科目", "ST");
        form.setStatus("VIEWABLE");

        BizException e = assertThrows(BizException.class,
                () -> examSubjectService.create(form));
        assertEquals(400, e.getCode());

        ExamSubjectQuery query = new ExamSubjectQuery();
        query.setStatus("VIEWABLE");
        assertEquals(400, assertThrows(BizException.class,
                () -> examSubjectService.page(query)).getCode());
    }

    @Test
    @DisplayName("详情：不存在抛 404，id 非法抛 400")
    void detailNotFoundAndBadId() {
        assertEquals(404, assertThrows(BizException.class,
                () -> examSubjectService.detail(1L)).getCode());
        assertEquals(400, assertThrows(BizException.class,
                () -> examSubjectService.detail(0L)).getCode());
    }

    @Test
    @DisplayName("修改：路径 ID 覆盖请求体 ID，不会改到别的记录")
    void updateIgnoresBodyId() {
        Long projectId = createProject("越权防护");
        Long idA = examSubjectService.create(dto(projectId, "科目A", "OV-A"));
        Long idB = examSubjectService.create(dto(projectId, "科目B", "OV-B"));

        ExamSubjectSaveDTO tamper = dto(projectId, "恶意改名", "OV-A");
        tamper.setId(idB);   // 请求体塞了 B 的 id

        examSubjectService.update(idA, tamper);

        assertEquals("恶意改名", examSubjectService.detail(idA).getName(), "应改路径上的记录");
        assertEquals("科目B", examSubjectService.detail(idB).getName(), "B 不应被影响");
    }

    @Test
    @DisplayName("修改：description 传 null 会清空（全量提交语义）")
    void updateClearsDescription() {
        Long projectId = createProject("清空说明");
        ExamSubjectSaveDTO form = dto(projectId, "科目", "DESC");
        form.setDescription("原说明");
        Long id = examSubjectService.create(form);

        examSubjectService.update(id, dto(projectId, "科目", "DESC"));

        assertNull(examSubjectService.detail(id).getDescription(),
                "PUT 全量语义下，不传 description 就是清空");
    }

    @Test
    @DisplayName("并发绕过预检时，数据库唯一索引兜底抛 DuplicateKeyException")
    void databaseUniqueIndexIsFinalGuard() {
        Long projectId = createProject("索引兜底");
        examSubjectService.create(dto(projectId, "科目A", "RACE"));

        // 模拟「两个请求同时通过预检」：绕过 Service 的查重，直接插 Mapper
        ExamSubject direct = new ExamSubject();
        direct.setProjectId(projectId);
        direct.setName("绕过预检");
        direct.setCode("RACE");
        direct.setStatus("ENABLED");

        assertThrows(DuplicateKeyException.class,
                () -> examSubjectMapper.insert(direct),
                "uk_project_code 应拦住绕过预检的重复插入");
    }

    // =====================================================================
    // 工具方法
    // =====================================================================

    private Long createProject(String name) {
        ExamProjectSaveDTO form = new ExamProjectSaveDTO();
        form.setName(name);
        form.setCode("P-" + UUID.randomUUID().toString().substring(0, 12));
        form.setSort(0);
        form.setStatus("ENABLED");
        return examProjectService.create(form);
    }

    private ExamSubjectSaveDTO dto(Long projectId, String name, String code) {
        ExamSubjectSaveDTO form = new ExamSubjectSaveDTO();
        form.setProjectId(projectId);
        form.setName(name);
        form.setCode(code);
        form.setStatus("ENABLED");
        return form;
    }

    /** 直接插入年度，绕过年度 Service 的校验（本测试关注科目，不关心年度规则） */
    private Long insertYear(Long projectId, int year) {
        Long id = Math.abs(UUID.randomUUID().getMostSignificantBits());
        jdbc.update("""
                INSERT INTO exam_project_year
                    (id, project_id, exam_year, enrollment_status, display_status)
                VALUES (?, ?, ?, 'NOT_STARTED', 'ENABLED')
                """, id, projectId, year);
        return id;
    }

    /** 直接插入年度科目关联；deleted 控制是否逻辑删除 */
    private void insertYearSubject(Long yearId, Long subjectId, boolean deleted) {
        jdbc.update("""
                INSERT INTO exam_year_subject
                    (id, project_year_id, subject_id, name_snapshot, deleted)
                VALUES (?, ?, ?, ?, ?)
                """, Math.abs(UUID.randomUUID().getMostSignificantBits()),
                yearId, subjectId, "快照名称", deleted ? 1 : 0);
    }
}
