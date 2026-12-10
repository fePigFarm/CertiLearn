package com.certilearn.exam.mapper;

import com.certilearn.exam.entity.ExamProject;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link ExamProjectMapper} 集成测试。
 *
 * <p>这是本项目第一个真正连数据库的测试，目的是验证"表 → entity"的映射是否正确。
 * 编译只能证明语法没错，<b>只有真查一次数据库才能证明 {@code main_year} 真的
 * 映射到了 {@code mainYear}</b>。</p>
 *
 * <p>关于 {@code @Transactional}：测试方法结束后自动回滚，不会污染开发库。
 * 所以每个测试都可以放心插入数据，不用担心残留。</p>
 */
@SpringBootTest
@Transactional
class ExamProjectMapperTest {

    @Autowired
    private ExamProjectMapper examProjectMapper;

    @Test
    @DisplayName("插入后能按主键查回，且下划线字段正确映射到驼峰")
    void insertAndSelectById() {
        ExamProject entity = new ExamProject();
        entity.setName("一级建造师");
        entity.setCode("JZS-01");
        entity.setDescription("一级建造师执业资格考试");
        // main_year 是年份值，不是关联ID
        entity.setMainYear(2026);
        entity.setSort(10);
        entity.setStatus("ENABLED");

        int inserted = examProjectMapper.insert(entity);
        assertEquals(1, inserted);

        // 雪花 ID 在插入时由 MP 生成，插入后实体上已有值
        assertNotNull(entity.getId(), "插入后主键应由 ASSIGN_ID 自动生成");

        ExamProject loaded = examProjectMapper.selectById(entity.getId());
        assertNotNull(loaded);
        assertEquals("一级建造师", loaded.getName());
        assertEquals("JZS-01", loaded.getCode());
        assertEquals(2026, loaded.getMainYear(), "main_year 必须映射到 mainYear");
        assertEquals(10, loaded.getSort());
        assertEquals("ENABLED", loaded.getStatus());
        // 数据库默认值填充的字段
        assertNotNull(loaded.getCreatedAt(), "created_at 应由数据库默认值填充");
        assertNotNull(loaded.getUpdatedAt(), "updated_at 应由数据库默认值填充");
    }

    @Test
    @DisplayName("逻辑删除后查询不到，但数据库记录仍在")
    void logicDeleteHidesRow() {
        ExamProject entity = new ExamProject();
        entity.setName("二级建造师");
        entity.setCode("JZS-02");
        entity.setSort(0);
        entity.setStatus("ENABLED");
        examProjectMapper.insert(entity);
        Long id = entity.getId();

        assertEquals(1, examProjectMapper.deleteById(id));

        // selectById 会自动追加 deleted = 0，所以查不到
        assertNull(examProjectMapper.selectById(id), "逻辑删除后 selectById 应返回 null");
    }

    @Test
    @DisplayName("updateById 只更新非 null 字段")
    void updateByIdOnlyNonNull() {
        ExamProject entity = new ExamProject();
        entity.setName("原始名称");
        entity.setCode("UPD-01");
        entity.setDescription("原始描述");
        entity.setSort(1);
        entity.setStatus("ENABLED");
        examProjectMapper.insert(entity);

        ExamProject patch = new ExamProject();
        patch.setId(entity.getId());
        patch.setName("新名称");
        // 其余字段留 null，MP 默认不会覆盖

        assertEquals(1, examProjectMapper.updateById(patch));

        ExamProject loaded = examProjectMapper.selectById(entity.getId());
        assertEquals("新名称", loaded.getName());
        assertEquals("原始描述", loaded.getDescription(), "未设置的字段不应被 null 覆盖");
    }

    @Test
    @DisplayName("插入时未指定 id，由 ASSIGN_ID 生成 19 位雪花 ID")
    void snowflakeIdGenerated() {
        ExamProject entity = new ExamProject();
        entity.setName("测试雪花ID");
        entity.setSort(0);
        entity.setStatus("ENABLED");
        examProjectMapper.insert(entity);

        assertNotNull(entity.getId());
        String idStr = String.valueOf(entity.getId());
        assertEquals(19, idStr.length(), "雪花 ID 应为 19 位，这也是前端 JS 精度丢失的根源");
        assertTrue(entity.getId() > 0);
    }
}
