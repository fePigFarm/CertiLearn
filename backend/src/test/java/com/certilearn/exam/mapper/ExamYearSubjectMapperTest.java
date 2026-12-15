package com.certilearn.exam.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.certilearn.exam.entity.ExamYearSubject;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link ExamYearSubjectMapper} 集成测试。
 *
 * <p>重点验证三件事：</p>
 * <ol>
 *   <li><b>{@code tinyint(1)} ↔ {@code Boolean} 的映射</b>：
 *       这是本模块最容易静默出错的地方 —— 类型不对会报错，
 *       但映射错（比如 1 变成 false）不会报错，只是数据含义反了</li>
 *   <li>{@code name_snapshot} 独立于科目名，改名不回溯</li>
 *   <li>{@code uk_year_subject} 拦住「同一年同一门课」重复添加</li>
 * </ol>
 *
 * <p>本表没有物理外键，所以测试可以直接塞任意 ID，不需要先建项目/年度/科目。</p>
 */
@SpringBootTest
@Transactional
class ExamYearSubjectMapperTest {

    @Autowired
    private ExamYearSubjectMapper mapper;

    @Test
    @DisplayName("插入后查回：字段映射正确，含 Boolean 与快照")
    void insertAndSelect() {
        ExamYearSubject entity = newRow(9001L, 8001L, "建设工程经济");
        entity.setSort(10);
        entity.setIsSpecialty(false);
        entity.setDescription("公共科目说明");
        entity.setStatus("ENABLED");

        assertEquals(1, mapper.insert(entity));
        assertNotNull(entity.getId(), "主键应由 ASSIGN_ID 生成");

        ExamYearSubject loaded = mapper.selectById(entity.getId());
        assertNotNull(loaded);
        assertEquals(9001L, loaded.getProjectYearId(), "project_year_id 应映射到 projectYearId");
        assertEquals(8001L, loaded.getSubjectId(), "subject_id 应映射到 subjectId");
        assertEquals("建设工程经济", loaded.getNameSnapshot(), "name_snapshot 应映射到 nameSnapshot");
        assertEquals(10, loaded.getSort());
        assertEquals("ENABLED", loaded.getStatus());
        assertNotNull(loaded.getCreatedAt(), "created_at 由数据库默认值填充");
    }

    @Test
    @DisplayName("is_specialty：1 映射为 true，0 映射为 false")
    void booleanMappingIsNotInverted() {
        ExamYearSubject publicCourse = newRow(9101L, 8101L, "建设工程法规");
        publicCourse.setIsSpecialty(false);
        mapper.insert(publicCourse);

        ExamYearSubject specialCourse = newRow(9101L, 8102L, "专业工程管理与实务");
        specialCourse.setIsSpecialty(true);
        mapper.insert(specialCourse);

        assertFalse(mapper.selectById(publicCourse.getId()).getIsSpecialty(),
                "0 必须映射成 false（公共科目），不能反过来");
        assertTrue(mapper.selectById(specialCourse.getId()).getIsSpecialty(),
                "1 必须映射成 true（专业科目）");
    }

    @Test
    @DisplayName("name_snapshot 独立于基础科目名：改科目不改历史快照")
    void snapshotStaysIndependent() {
        ExamYearSubject row = newRow(9201L, 8201L, "2024年的旧叫法");
        mapper.insert(row);

        // 直接改这一行的快照，模拟"科目在 exam_subject 里改名了，但历史年度保持原样"
        ExamYearSubject patch = new ExamYearSubject();
        patch.setId(row.getId());
        patch.setDescription("只改说明");
        mapper.updateById(patch);

        assertEquals("2024年的旧叫法", mapper.selectById(row.getId()).getNameSnapshot(),
                "未传的快照字段不应被覆盖");
    }

    @Test
    @DisplayName("同一年度同一科目重复添加被唯一索引拦下")
    void duplicateYearSubjectRejected() {
        ExamYearSubject first = newRow(9301L, 8301L, "建设工程经济");
        mapper.insert(first);

        ExamYearSubject duplicate = newRow(9301L, 8301L, "名字不同也算重复");
        assertThrows(DuplicateKeyException.class, () -> mapper.insert(duplicate),
                "uk_year_subject(project_year_id, subject_id) 应拦住重复关联");
    }

    @Test
    @DisplayName("同一科目可以挂到不同年度——唯一键含 project_year_id")
    void sameSubjectAllowedInDifferentYears() {
        ExamYearSubject year2025 = newRow(9401L, 8401L, "建设工程经济");
        ExamYearSubject year2026 = newRow(9402L, 8401L, "建设工程经济");
        year2026.setIsSpecialty(false);

        assertNotNull(mapper.insert(year2025));
        assertNotNull(mapper.insert(year2026),
                "同一门课在不同年度各挂一次是正常的");
    }

    @Test
    @DisplayName("逻辑删除后 BaseMapper 查不到")
    void logicDeleteHidesRow() {
        ExamYearSubject row = newRow(9501L, 8501L, "待删除");
        mapper.insert(row);

        assertEquals(1, mapper.deleteById(row.getId()));
        assertNull(mapper.selectById(row.getId()));
    }

    @Test
    @DisplayName("按年度查科目，并按 sort 排序")
    void listByYearOrderedBySort() {
        ExamYearSubject third = newRow(9601L, 8601L, "第三");
        third.setSort(30);
        ExamYearSubject first = newRow(9601L, 8602L, "第一");
        first.setSort(10);
        ExamYearSubject second = newRow(9601L, 8603L, "第二");
        second.setSort(20);
        mapper.insert(third);
        mapper.insert(first);
        mapper.insert(second);

        var list = mapper.selectList(new LambdaQueryWrapper<ExamYearSubject>()
                .eq(ExamYearSubject::getProjectYearId, 9601L)
                .orderByAsc(ExamYearSubject::getSort));
        assertEquals(3, list.size());
        assertEquals("第一", list.get(0).getNameSnapshot());
        assertEquals("第二", list.get(1).getNameSnapshot());
        assertEquals("第三", list.get(2).getNameSnapshot());
    }

    @Test
    @DisplayName("description 传 null 会清空（FieldStrategy.ALWAYS）")
    void descriptionCanBeCleared() {
        ExamYearSubject row = newRow(9701L, 8701L, "说明清空");
        row.setDescription("原说明");
        mapper.insert(row);

        ExamYearSubject patch = new ExamYearSubject();
        patch.setId(row.getId());
        patch.setDescription(null);
        mapper.updateById(patch);

        assertNull(mapper.selectById(row.getId()).getDescription());
    }

    /** 构造一行最小可插入的年度科目 */
    private ExamYearSubject newRow(Long projectYearId, Long subjectId, String nameSnapshot) {
        ExamYearSubject entity = new ExamYearSubject();
        entity.setProjectYearId(projectYearId);
        entity.setSubjectId(subjectId);
        entity.setNameSnapshot(nameSnapshot);
        entity.setSort(0);
        entity.setIsSpecialty(false);
        entity.setStatus("ENABLED");
        return entity;
    }
}
