package com.certilearn.exam.converter.admin;

import com.certilearn.exam.dto.ExamSubjectSaveDTO;
import com.certilearn.exam.entity.ExamSubject;
import com.certilearn.exam.vo.admin.ExamSubjectAdminVO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * {@link ExamSubjectAdminConverter} 的单元测试。
 *
 * <p>纯字段搬运，不起 Spring 容器 —— 这类测试价值在于<b>锁住「哪些字段该复制、哪些不该」</b>。
 * 尤其 {@code deleted} 必须排除，否则内部字段会泄露到接口响应里。</p>
 */
class ExamSubjectAdminConverterTest {

    @Test
    @DisplayName("entity → VO（带项目信息）：字段完整，deleted 不暴露")
    void entityToVoWithProject() {
        ExamSubject entity = subject();
        entity.setDeleted(0);

        ExamSubjectAdminVO vo = ExamSubjectAdminConverter.toVO(entity, "一级建造师", "JZS");

        assertEquals(1001L, vo.getId());
        assertEquals(2001L, vo.getProjectId());
        assertEquals("一级建造师", vo.getProjectName());
        assertEquals("JZS", vo.getProjectCode());
        assertEquals("建设工程经济", vo.getName());
        assertEquals("JZJJ", vo.getCode());
        assertEquals("公共科目", vo.getDescription());
        assertEquals("ENABLED", vo.getStatus());
        assertEquals(300L, vo.getCreatedBy());
        assertEquals(400L, vo.getUpdatedBy());
        assertNotNull(vo.getCreatedAt());
        assertNotNull(vo.getUpdatedAt());
        // VO 没有 deleted 字段，编译期即保证不暴露；此处用反射兜底防将来误加
        boolean hasDeleted = java.util.Arrays.stream(ExamSubjectAdminVO.class.getDeclaredFields())
                .anyMatch(f -> f.getName().equals("deleted"));
        assertFalse(hasDeleted, "VO 不应包含 deleted 字段");
    }

    @Test
    @DisplayName("entity → VO（不带项目信息）：项目字段为 null")
    void entityToVoWithoutProject() {
        ExamSubjectAdminVO vo = ExamSubjectAdminConverter.toVO(subject());

        assertEquals("建设工程经济", vo.getName());
        assertNull(vo.getProjectName(), "未提供项目信息时名称应为 null");
        assertNull(vo.getProjectCode());
    }

    @Test
    @DisplayName("项目已被逻辑删除时，传 null 也不该报错")
    void deletedProjectLeavesNullNames() {
        ExamSubjectAdminVO vo = ExamSubjectAdminConverter.toVO(subject(), null, null);

        assertNotNull(vo.getId());
        assertNull(vo.getProjectName());
        assertNull(vo.getProjectCode());
    }

    @Test
    @DisplayName("null 实体返回 null，不抛异常")
    void nullEntityReturnsNull() {
        assertNull(ExamSubjectAdminConverter.toVO((ExamSubject) null));
        assertNull(ExamSubjectAdminConverter.toVO(null, "项目", "CODE"));
    }

    @Test
    @DisplayName("DTO → entity：复制可编辑字段，不复制 deleted/createdAt")
    void dtoToEntity() {
        ExamSubjectSaveDTO dto = new ExamSubjectSaveDTO();
        dto.setId(1001L);
        dto.setProjectId(2001L);
        dto.setName("建设工程经济");
        dto.setCode("JZJJ");
        dto.setDescription("公共科目");
        dto.setStatus("ENABLED");

        ExamSubject entity = ExamSubjectAdminConverter.toEntity(dto);

        assertEquals(1001L, entity.getId());
        assertEquals(2001L, entity.getProjectId());
        assertEquals("建设工程经济", entity.getName());
        assertEquals("JZJJ", entity.getCode());
        assertEquals("公共科目", entity.getDescription());
        assertEquals("ENABLED", entity.getStatus());
        assertNull(entity.getDeleted(), "deleted 应由数据库默认值填充，不从 DTO 复制");
        assertNull(entity.getCreatedAt(), "created_at 由数据库填充");
        assertNull(entity.getCreatedBy(), "created_by 将来由 MetaObjectHandler 填充");
    }

    @Test
    @DisplayName("DTO → entity：description 为 null 时保留 null（用于清空）")
    void dtoToEntityKeepsNullDescription() {
        ExamSubjectSaveDTO dto = new ExamSubjectSaveDTO();
        dto.setProjectId(2001L);
        dto.setName("科目");
        dto.setStatus("ENABLED");
        dto.setDescription(null);

        assertNull(ExamSubjectAdminConverter.toEntity(dto).getDescription(),
                "null 必须原样保留，否则 FieldStrategy.ALWAYS 的清空能力失效");
    }

    private ExamSubject subject() {
        ExamSubject entity = new ExamSubject();
        entity.setId(1001L);
        entity.setProjectId(2001L);
        entity.setName("建设工程经济");
        entity.setCode("JZJJ");
        entity.setDescription("公共科目");
        entity.setStatus("ENABLED");
        entity.setCreatedBy(300L);
        entity.setUpdatedBy(400L);
        entity.setCreatedAt(LocalDateTime.of(2026, 1, 1, 0, 0));
        entity.setUpdatedAt(LocalDateTime.of(2026, 1, 2, 0, 0));
        return entity;
    }
}
