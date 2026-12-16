package com.certilearn.exam.converter.admin;

import com.certilearn.exam.dto.ExamYearSubjectSaveDTO;
import com.certilearn.exam.entity.ExamYearSubject;
import com.certilearn.exam.mapper.result.ExamYearSubjectWithDetail;
import com.certilearn.exam.vo.admin.ExamYearSubjectAdminVO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link ExamYearSubjectAdminConverter} 的单元测试。
 *
 * <p>纯字段搬运，不起 Spring 容器。价值在于锁住两件事：</p>
 * <ol>
 *   <li>哪些字段该复制、{@code deleted} 不该暴露</li>
 *   <li>{@code specialtyLabel} 的推导方向没写反（这是最容易静默出错的地方）</li>
 * </ol>
 */
class ExamYearSubjectAdminConverterTest {

    @Test
    @DisplayName("联查结果 → VO：字段完整，deleted 不暴露")
    void toVoCopiesAllFields() {
        ExamYearSubjectWithDetail row = row();

        ExamYearSubjectAdminVO vo = ExamYearSubjectAdminConverter.toVO(row);

        assertEquals(1001L, vo.getId());
        assertEquals(9001L, vo.getProjectYearId());
        assertEquals(8001L, vo.getSubjectId());
        assertEquals("建设工程经济（2026版）", vo.getNameSnapshot());
        assertEquals("建设工程经济", vo.getSubjectName());
        assertEquals(5001L, vo.getProjectId());
        assertEquals("一级建造师", vo.getProjectName());
        assertEquals(2026, vo.getExamYear());
        assertEquals(10, vo.getSort());
        assertEquals("公共科目说明", vo.getDescription());
        assertEquals("ENABLED", vo.getStatus());
        assertEquals(300L, vo.getCreatedBy());
        assertEquals(400L, vo.getUpdatedBy());

        boolean hasDeleted = java.util.Arrays.stream(ExamYearSubjectAdminVO.class.getDeclaredFields())
                .anyMatch(f -> f.getName().equals("deleted"));
        assertFalse(hasDeleted, "VO 不应包含 deleted 字段");
    }

    @Test
    @DisplayName("分类标签推导：false → 公共科目，true → 专业科目")
    void specialtyLabelDirection() {
        ExamYearSubjectWithDetail publicCourse = row();
        publicCourse.setIsSpecialty(false);
        assertEquals("公共科目", ExamYearSubjectAdminConverter.toVO(publicCourse).getSpecialtyLabel());

        ExamYearSubjectWithDetail specialCourse = row();
        specialCourse.setIsSpecialty(true);
        assertEquals("专业科目", ExamYearSubjectAdminConverter.toVO(specialCourse).getSpecialtyLabel());
    }

    @Test
    @DisplayName("关联对象被删时，名称字段为 null 但不报错")
    void deletedRelationsLeaveNullNames() {
        ExamYearSubjectWithDetail row = row();
        row.setProjectName(null);
        row.setSubjectName(null);

        ExamYearSubjectAdminVO vo = ExamYearSubjectAdminConverter.toVO(row);

        assertNull(vo.getProjectName());
        assertNull(vo.getSubjectName());
        assertEquals("建设工程经济（2026版）", vo.getNameSnapshot(),
                "快照名与关联对象无关，必须保留");
    }

    @Test
    @DisplayName("null 输入返回 null，不抛异常")
    void nullInputReturnsNull() {
        assertNull(ExamYearSubjectAdminConverter.toVO(null));
        assertNull(ExamYearSubjectAdminConverter.toEntity(null));
    }

    @Test
    @DisplayName("DTO → entity：复制可编辑字段，nameSnapshot 取用户输入")
    void toEntityCopiesUserInput() {
        ExamYearSubjectSaveDTO dto = new ExamYearSubjectSaveDTO();
        dto.setId(1001L);
        dto.setProjectYearId(9001L);
        dto.setSubjectId(8001L);
        dto.setNameSnapshot("运营自己起的名字");
        dto.setSort(5);
        dto.setIsSpecialty(true);
        dto.setDescription("说明");
        dto.setStatus("ENABLED");

        ExamYearSubject entity = ExamYearSubjectAdminConverter.toEntity(dto);

        assertEquals(1001L, entity.getId());
        assertEquals(9001L, entity.getProjectYearId());
        assertEquals(8001L, entity.getSubjectId());
        assertEquals("运营自己起的名字", entity.getNameSnapshot(),
                "快照名必须取用户输入，不能从科目表覆盖");
        assertEquals(5, entity.getSort());
        assertTrue(entity.getIsSpecialty());
        assertEquals("说明", entity.getDescription());
        assertEquals("ENABLED", entity.getStatus());
        assertNull(entity.getDeleted(), "deleted 由数据库默认值填充");
        assertNull(entity.getCreatedAt(), "created_at 由数据库填充");
    }

    @Test
    @DisplayName("DTO → entity：description 为 null 时保留 null（用于清空）")
    void toEntityKeepsNullDescription() {
        ExamYearSubjectSaveDTO dto = new ExamYearSubjectSaveDTO();
        dto.setProjectYearId(9001L);
        dto.setSubjectId(8001L);
        dto.setNameSnapshot("科目");
        dto.setIsSpecialty(false);
        dto.setStatus("ENABLED");
        dto.setDescription(null);

        assertNull(ExamYearSubjectAdminConverter.toEntity(dto).getDescription(),
                "null 必须原样保留，否则 FieldStrategy.ALWAYS 的清空能力失效");
    }

    @Test
    @DisplayName("DTO → entity：isSpecialty 为 false 时不被当成 null 丢掉")
    void toEntityKeepsFalseSpecialty() {
        ExamYearSubjectSaveDTO dto = new ExamYearSubjectSaveDTO();
        dto.setProjectYearId(9001L);
        dto.setSubjectId(8001L);
        dto.setNameSnapshot("科目");
        dto.setIsSpecialty(false);
        dto.setStatus("ENABLED");

        assertEquals(false, ExamYearSubjectAdminConverter.toEntity(dto).getIsSpecialty(),
                "公共科目（false）是有效值，不能变成 null");
    }

    private ExamYearSubjectWithDetail row() {
        ExamYearSubjectWithDetail row = new ExamYearSubjectWithDetail();
        row.setId(1001L);
        row.setProjectYearId(9001L);
        row.setSubjectId(8001L);
        row.setNameSnapshot("建设工程经济（2026版）");
        row.setSubjectName("建设工程经济");
        row.setProjectId(5001L);
        row.setProjectName("一级建造师");
        row.setExamYear(2026);
        row.setSort(10);
        row.setIsSpecialty(false);
        row.setDescription("公共科目说明");
        row.setStatus("ENABLED");
        row.setCreatedBy(300L);
        row.setUpdatedBy(400L);
        row.setCreatedAt(LocalDateTime.of(2026, 1, 1, 0, 0));
        row.setUpdatedAt(LocalDateTime.of(2026, 1, 2, 0, 0));
        return row;
    }
}
