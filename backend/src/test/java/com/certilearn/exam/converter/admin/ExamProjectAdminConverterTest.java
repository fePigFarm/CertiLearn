package com.certilearn.exam.converter.admin;

import com.certilearn.exam.dto.ExamProjectSaveDTO;
import com.certilearn.exam.entity.ExamProject;
import com.certilearn.exam.vo.admin.ExamProjectAdminVO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * {@link ExamProjectAdminConverter} 的单元测试。
 *
 * <p>纯 POJO 转换，不起 Spring 容器。</p>
 */
class ExamProjectAdminConverterTest {

    @Test
    @DisplayName("entity 转 VO：内部字段 deleted 不被复制")
    void entityToVoExcludesDeleted() {
        ExamProject entity = new ExamProject();
        entity.setId(1L);
        entity.setName("一级建造师");
        entity.setCode("JZS");
        entity.setDescription("描述");
        entity.setMainYear(2026);
        entity.setSort(10);
        entity.setStatus("ENABLED");
        entity.setCreatedBy(100L);
        entity.setUpdatedBy(200L);
        entity.setCreatedAt(LocalDateTime.of(2026, 1, 1, 0, 0));
        entity.setUpdatedAt(LocalDateTime.of(2026, 1, 2, 0, 0));
        entity.setDeleted(0);

        ExamProjectAdminVO vo = ExamProjectAdminConverter.toVO(entity);

        assertNotNull(vo);
        assertEquals(1L, vo.getId());
        assertEquals("一级建造师", vo.getName());
        assertEquals(2026, vo.getMainYear());
        assertEquals(100L, vo.getCreatedBy());
        // VO 没有 deleted 属性，这行能编译就说明设计正确；
        // 若将来有人给 VO 加了 deleted，本测试的编译与断言都需要重新审视
    }

    @Test
    @DisplayName("DTO 转 entity：新增时 id 为 null")
    void dtoToEntityForInsert() {
        ExamProjectSaveDTO dto = new ExamProjectSaveDTO();
        dto.setName("二级建造师");
        dto.setCode("EJS");
        dto.setMainYear(2027);
        dto.setSort(5);
        dto.setStatus("ENABLED");

        ExamProject entity = ExamProjectAdminConverter.toEntity(dto);

        assertNull(entity.getId(), "新增时 id 应为 null，由 ASSIGN_ID 生成");
        assertEquals("二级建造师", entity.getName());
        assertEquals(2027, entity.getMainYear());
    }

    @Test
    @DisplayName("DTO 转 entity：修改时 id 被保留")
    void dtoToEntityForUpdate() {
        ExamProjectSaveDTO dto = new ExamProjectSaveDTO();
        dto.setId(999L);
        dto.setName("改名后");
        dto.setStatus("DISABLED");

        ExamProject entity = ExamProjectAdminConverter.toEntity(dto);

        assertEquals(999L, entity.getId(), "修改时 id 应保留，用于 updateById");
    }

    @Test
    @DisplayName("null 输入返回 null，不抛异常")
    void nullSafe() {
        assertNull(ExamProjectAdminConverter.toVO(null));
        assertNull(ExamProjectAdminConverter.toEntity(null));
    }
}
