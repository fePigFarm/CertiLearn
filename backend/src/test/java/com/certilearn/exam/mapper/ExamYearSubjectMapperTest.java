package com.certilearn.exam.mapper;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.certilearn.exam.dto.ExamYearSubjectQuery;
import com.certilearn.exam.entity.ExamYearSubject;
import com.certilearn.exam.mapper.result.ExamYearSubjectWithDetail;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link ExamYearSubjectMapper} 的联查与约束测试。
 *
 * <p>重点验证四件事：</p>
 * <ol>
 *   <li><b>四表联查</b>：年度值、项目名、基础科目名都正确带出</li>
 *   <li><b>LEFT JOIN 语义</b>：关联对象被删时主记录仍然出现（不能凭空消失）</li>
 *   <li><b>逻辑删除后可重建</b>：active_unique 生成列解决唯一键占用问题</li>
 *   <li><b>引用检查</b>：专业挂载后 can't delete</li>
 * </ol>
 *
 * <p>直接用 JdbcTemplate 造关联数据，避免依赖其他模块的 Service（那些模块有自己的校验）。</p>
 */
@SpringBootTest
@Transactional
class ExamYearSubjectMapperTest {

    @Autowired
    private ExamYearSubjectMapper mapper;
    @Autowired
    private JdbcTemplate jdbc;

    @Test
    @DisplayName("联查：年度值、项目名、基础科目名都正确带出")
    void pageWithDetailJoinsAllTables() {
        Fixture f = fixture("一级建造师", 2026, "建设工程经济");
        insertYearSubject(7001L, f.yearId, f.subjectId, "建设工程经济（2026版）", false, 10);

        ExamYearSubjectQuery query = new ExamYearSubjectQuery();
        query.setProjectYearId(f.yearId);

        IPage<ExamYearSubjectWithDetail> page = mapper.selectPageWithDetail(new Page<>(1, 10), query);
        assertEquals(1L, page.getTotal());
        ExamYearSubjectWithDetail row = page.getRecords().get(0);

        assertEquals(2026, row.getExamYear(), "exam_year 应来自 exam_project_year");
        assertEquals(f.projectId, row.getProjectId(), "project_id 应来自 exam_project");
        assertEquals("一级建造师", row.getProjectName(), "项目名应联查带出");
        assertEquals("建设工程经济", row.getSubjectName(), "基础科目当前名应联查带出");
        assertEquals("建设工程经济（2026版）", row.getNameSnapshot(),
                "快照名与基础科目名是两个字段，不能互相覆盖");
        assertFalse(row.getIsSpecialty());
    }

    @Test
    @DisplayName("LEFT JOIN：年度被删后，年度科目仍能查出（项目名为空）")
    void leftJoinKeepsRowWhenParentDeleted() {
        Fixture f = fixture("将被删除的项目", 2026, "建设工程法规");
        insertYearSubject(7002L, f.yearId, f.subjectId, "建设工程法规", false, 0);
        // 逻辑删除项目
        jdbc.update("UPDATE exam_project SET deleted = 1 WHERE id = ?", f.projectId);

        ExamYearSubjectQuery query = new ExamYearSubjectQuery();
        query.setProjectYearId(f.yearId);
        List<ExamYearSubjectWithDetail> rows = mapper.selectPageWithDetail(new Page<>(1, 10), query).getRecords();

        assertEquals(1, rows.size(), "关联项目被删，年度科目本身不应消失");
        assertNull(rows.get(0).getProjectName(), "项目名为空，前端展示兜底文案");
        assertNotNull(rows.get(0).getNameSnapshot(), "年度科目自身数据完整");
    }

    @Test
    @DisplayName("LEFT JOIN：基础科目被删后，年度科目仍能查出，subjectName 为空")
    void leftJoinKeepsRowWhenSubjectDeleted() {
        Fixture f = fixture("项目", 2026, "待删科目");
        insertYearSubject(7003L, f.yearId, f.subjectId, "待删科目的快照名", false, 0);
        jdbc.update("UPDATE exam_subject SET deleted = 1 WHERE id = ?", f.subjectId);

        ExamYearSubjectQuery query = new ExamYearSubjectQuery();
        query.setProjectYearId(f.yearId);
        List<ExamYearSubjectWithDetail> rows = mapper.selectPageWithDetail(new Page<>(1, 10), query).getRecords();

        assertEquals(1, rows.size(), "基础科目被删，年度科目仍应可见（快照名还在）");
        assertNull(rows.get(0).getSubjectName());
        assertEquals("待删科目的快照名", rows.get(0).getNameSnapshot(),
                "这正是快照的价值：科目没了，当年叫法还留着");
    }

    @Test
    @DisplayName("逻辑删除后可以重新添加同一门课——active_unique 解决唯一键占用")
    void canRecreateAfterLogicalDelete() {
        Fixture f = fixture("项目", 2026, "建设工程经济");

        Long first = insertYearSubject(7004L, f.yearId, f.subjectId, "第一次添加", false, 0);
        mapper.deleteById(first);

        // 旧索引会在这里抛 DuplicateKeyException
        Long second = insertYearSubject(7005L, f.yearId, f.subjectId, "删除后重新添加", false, 0);
        assertNotNull(second);

        // 再来一轮，验证允许多条历史
        mapper.deleteById(second);
        Long third = insertYearSubject(7006L, f.yearId, f.subjectId, "第三次", false, 0);
        assertNotNull(third);

        Integer total = jdbc.queryForObject(
                "SELECT COUNT(*) FROM exam_year_subject WHERE project_year_id = ? AND subject_id = ?",
                Integer.class, f.yearId, f.subjectId);
        assertEquals(3, total, "三条历史都应保留在表中");

        ExamYearSubjectQuery query = new ExamYearSubjectQuery();
        query.setProjectYearId(f.yearId);
        assertEquals(1L, mapper.selectPageWithDetail(new Page<>(1, 10), query).getTotal(),
                "列表只显示未删除的那一条");
    }

    @Test
    @DisplayName("未删除的重复关联仍被唯一索引拦下")
    void duplicateActiveRejected() {
        Fixture f = fixture("项目", 2026, "建设工程经济");
        insertYearSubject(7007L, f.yearId, f.subjectId, "第一条", false, 0);

        ExamYearSubject duplicate = new ExamYearSubject();
        duplicate.setProjectYearId(f.yearId);
        duplicate.setSubjectId(f.subjectId);
        duplicate.setNameSnapshot("重复添加");
        duplicate.setSort(0);
        duplicate.setIsSpecialty(false);
        duplicate.setStatus("ENABLED");

        assertThrows(DuplicateKeyException.class, () -> mapper.insert(duplicate),
                "同年度同一门课未删除时不能重复");
    }

    @Test
    @DisplayName("按分类筛选：true 只要专业课，false 只要公共课")
    void filterBySpecialty() {
        Fixture f = fixture("项目", 2026, "科目");
        insertYearSubject(7008L, f.yearId, f.subjectId, "公共课", false, 0);
        insertYearSubject(7009L, f.yearId, insertSubject(f.projectId, "专业课"), "专业课", true, 1);

        ExamYearSubjectQuery onlySpecialty = new ExamYearSubjectQuery();
        onlySpecialty.setProjectYearId(f.yearId);
        onlySpecialty.setIsSpecialty(true);
        List<ExamYearSubjectWithDetail> special = mapper
                .selectPageWithDetail(new Page<>(1, 10), onlySpecialty).getRecords();
        assertEquals(1, special.size());
        assertEquals("专业课", special.get(0).getNameSnapshot());

        ExamYearSubjectQuery onlyPublic = new ExamYearSubjectQuery();
        onlyPublic.setProjectYearId(f.yearId);
        onlyPublic.setIsSpecialty(false);
        List<ExamYearSubjectWithDetail> pub = mapper
                .selectPageWithDetail(new Page<>(1, 10), onlyPublic).getRecords();
        assertEquals(1, pub.size());
        assertEquals("公共课", pub.get(0).getNameSnapshot());

        // 不传分类 = 不限
        ExamYearSubjectQuery all = new ExamYearSubjectQuery();
        all.setProjectYearId(f.yearId);
        assertEquals(2L, mapper.selectPageWithDetail(new Page<>(1, 10), all).getTotal());
    }

    @Test
    @DisplayName("关键字搜快照名，不搜基础科目的当前名")
    void keywordSearchesSnapshotNotSubjectName() {
        Fixture f = fixture("项目", 2026, "建设工程经济");
        insertYearSubject(7010L, f.yearId, f.subjectId, "旧叫法", false, 0);

        ExamYearSubjectQuery bySnapshot = new ExamYearSubjectQuery();
        bySnapshot.setProjectYearId(f.yearId);
        bySnapshot.setKeyword("旧叫法");
        assertEquals(1L, mapper.selectPageWithDetail(new Page<>(1, 10), bySnapshot).getTotal());

        ExamYearSubjectQuery bySubjectName = new ExamYearSubjectQuery();
        bySubjectName.setProjectYearId(f.yearId);
        bySubjectName.setKeyword("建设工程经济");
        assertEquals(0L, mapper.selectPageWithDetail(new Page<>(1, 10), bySubjectName).getTotal(),
                "本表关键字搜的是快照名，不跨表搜科目当前名");
    }

    @Test
    @DisplayName("反向查询：某门课被哪些年度开过")
    void queryBySubjectId() {
        Long projectId = insertProject("项目");
        Long subjectId = insertSubject(projectId, "建设工程经济");
        Long year2025 = insertYear(projectId, 2025);
        Long year2026 = insertYear(projectId, 2026);

        insertYearSubject(7011L, year2025, subjectId, "2025年的叫法", false, 0);
        insertYearSubject(7012L, year2026, subjectId, "2026年的叫法", false, 0);

        ExamYearSubjectQuery query = new ExamYearSubjectQuery();
        query.setSubjectId(subjectId);
        List<ExamYearSubjectWithDetail> rows =
                mapper.selectPageWithDetail(new Page<>(1, 10), query).getRecords();

        assertEquals(2, rows.size(), "同一门课可以挂在多个年度");
        assertEquals(2025, rows.get(0).getExamYear());
        assertEquals(2026, rows.get(1).getExamYear());
    }

    @Test
    @DisplayName("引用检查：还没挂专业时返回 false")
    void existsActiveSpecialty_falseWhenNoSpecialty() {
        Fixture f = fixture("项目", 2026, "专业工程管理与实务");
        Long yearSubjectId = insertYearSubject(7013L, f.yearId, f.subjectId, "专业实务", true, 0);

        assertFalse(mapper.existsActiveSpecialty(yearSubjectId), "还没挂专业");
    }

    /**
     * 为什么这个测试单独写、且只查一次。
     *
     * <p>MyBatis 一级缓存（{@code localCacheScope} 默认 SESSION）会缓存同一 SqlSession
     * 内的查询结果。本测试用 {@link JdbcTemplate} 造数据，它<b>绕过 MyBatis</b>，
     * 因此不会让一级缓存失效 —— 如果同一测试里先查一次 false、再用 JdbcTemplate 插入、
     * 然后查第二次，第二次会命中缓存仍返回 false，看起来像"查询有 bug"，其实是测试写法问题。</p>
     *
     * <p>生产代码不存在这个问题：写操作都走 MyBatis，会自动清缓存。</p>
     */
    @Test
    @DisplayName("引用检查：挂了专业后返回 true")
    void existsActiveSpecialty_trueWhenSpecialtyExists() {
        Fixture f = fixture("项目", 2026, "专业工程管理与实务");
        Long yearSubjectId = insertYearSubject(7013L, f.yearId, f.subjectId, "专业实务", true, 0);

        // 先插入再查，整个测试只查一次，避开一级缓存
        jdbc.update("""
                INSERT INTO exam_specialty (id, year_subject_id, name, code, status)
                VALUES (?, ?, '建筑工程', 'BUILDING', 'ENABLED')
                """, 7014L, yearSubjectId);

        assertTrue(mapper.existsActiveSpecialty(yearSubjectId), "挂了一个专业");
    }

    @Test
    @DisplayName("引用检查：专业被逻辑删除后不算引用")
    void deletedSpecialtyDoesNotCount() {
        Fixture f = fixture("项目", 2026, "专业工程管理与实务");
        Long yearSubjectId = insertYearSubject(7015L, f.yearId, f.subjectId, "专业实务", true, 0);
        jdbc.update("""
                INSERT INTO exam_specialty (id, year_subject_id, name, code, status, deleted)
                VALUES (?, ?, '市政公用工程', 'MUNICIPAL', 'ENABLED', 1)
                """, 7016L, yearSubjectId);

        assertFalse(mapper.existsActiveSpecialty(yearSubjectId),
                "已删除的专业不阻止删除年度科目");
    }

    @Test
    @DisplayName("selectActiveForUpdate 能查到未删除记录，查不到已删除")
    void selectForUpdate() {
        Fixture f = fixture("项目", 2026, "科目");
        Long id = insertYearSubject(7017L, f.yearId, f.subjectId, "加锁测试", false, 0);

        ExamYearSubject locked = mapper.selectActiveForUpdate(id);
        assertNotNull(locked);
        assertEquals("加锁测试", locked.getNameSnapshot());
        assertFalse(locked.getIsSpecialty(), "tinyint(1) 应映射为 Boolean");

        mapper.deleteById(id);
        assertNull(mapper.selectActiveForUpdate(id), "已删除的不应被查到");
    }

    // ================= 造数据工具 =================

    private record Fixture(Long projectId, Long yearId, Long subjectId) {
    }

    private Fixture fixture(String projectName, int year, String subjectName) {
        Long projectId = insertProject(projectName);
        return new Fixture(projectId, insertYear(projectId, year),
                insertSubject(projectId, subjectName));
    }

    private Long insertProject(String name) {
        Long id = Math.abs(java.util.UUID.randomUUID().getMostSignificantBits());
        jdbc.update("""
                INSERT INTO exam_project (id, name, code, sort, status)
                VALUES (?, ?, ?, 0, 'ENABLED')
                """, id, name, "P-" + id);
        return id;
    }

    private Long insertYear(Long projectId, int year) {
        Long id = Math.abs(java.util.UUID.randomUUID().getMostSignificantBits());
        jdbc.update("""
                INSERT INTO exam_project_year (id, project_id, exam_year, enrollment_status, display_status)
                VALUES (?, ?, ?, 'NOT_STARTED', 'ENABLED')
                """, id, projectId, year);
        return id;
    }

    private Long insertSubject(Long projectId, String name) {
        Long id = Math.abs(java.util.UUID.randomUUID().getMostSignificantBits());
        jdbc.update("""
                INSERT INTO exam_subject (id, project_id, name, status)
                VALUES (?, ?, ?, 'ENABLED')
                """, id, projectId, name);
        return id;
    }

    private Long insertYearSubject(Long id, Long yearId, Long subjectId,
                                   String snapshot, boolean specialty, int sort) {
        ExamYearSubject entity = new ExamYearSubject();
        entity.setId(id);
        entity.setProjectYearId(yearId);
        entity.setSubjectId(subjectId);
        entity.setNameSnapshot(snapshot);
        entity.setSort(sort);
        entity.setIsSpecialty(specialty);
        entity.setStatus("ENABLED");
        mapper.insert(entity);
        return entity.getId();
    }
}
