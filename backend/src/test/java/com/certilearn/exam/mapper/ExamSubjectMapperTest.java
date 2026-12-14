package com.certilearn.exam.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.certilearn.exam.entity.ExamSubject;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * {@link ExamSubjectMapper} 集成测试。
 *
 * <p>编译只能证明语法没错，只有真连一次数据库才能证明「列名 → 属性名」映射正确，
 * 以及唯一索引的行为符合预期。</p>
 *
 * <p>{@code @Transactional} 让每个测试结束后回滚，不污染开发库。</p>
 */
@SpringBootTest
@Transactional
class ExamSubjectMapperTest {

    @Autowired
    private ExamSubjectMapper examSubjectMapper;

    @Test
    @DisplayName("插入后按主键查回，字段映射正确")
    void insertAndSelectById() {
        ExamSubject entity = new ExamSubject();
        entity.setProjectId(1001L);
        entity.setName("建设工程经济");
        entity.setCode("JZJJ");
        entity.setDescription("一级建造师公共科目");
        entity.setStatus("ENABLED");

        assertEquals(1, examSubjectMapper.insert(entity));
        assertNotNull(entity.getId(), "插入后主键应由 ASSIGN_ID 生成");

        ExamSubject loaded = examSubjectMapper.selectById(entity.getId());
        assertNotNull(loaded);
        assertEquals(1001L, loaded.getProjectId(), "project_id 必须映射到 projectId");
        assertEquals("建设工程经济", loaded.getName());
        assertEquals("JZJJ", loaded.getCode());
        assertEquals("ENABLED", loaded.getStatus());
        assertNotNull(loaded.getCreatedAt(), "created_at 应由数据库默认值填充");
        assertNotNull(loaded.getUpdatedAt(), "updated_at 应由数据库默认值填充");
    }

    @Test
    @DisplayName("编码为空时允许插入多条——唯一索引不约束 NULL")
    void nullCodeAllowsMultipleRows() {
        ExamSubject first = subject(null, "无编码科目A");
        ExamSubject second = subject(null, "无编码科目B");

        assertNotNull(examSubjectMapper.insert(first));
        assertNotNull(examSubjectMapper.insert(second),
                "code 为 NULL 时不应触发唯一索引冲突");
    }

    @Test
    @DisplayName("同项目内编码重复被数据库拦下")
    void duplicateCodeInSameProjectRejected() {
        examSubjectMapper.insert(subject("DUP-CODE", "科目A"));

        ExamSubject duplicate = subject("DUP-CODE", "科目B");
        assertThrows(DuplicateKeyException.class, () -> examSubjectMapper.insert(duplicate),
                "uk_project_code 应拦住同项目内的重复编码");
    }

    @Test
    @DisplayName("不同项目可以使用相同编码——复合唯一键的核心语义")
    void sameCodeAllowedAcrossProjects() {
        ExamSubject inA = subject("SAME", "项目A的科目");
        inA.setProjectId(2001L);
        ExamSubject inB = subject("SAME", "项目B的科目");
        inB.setProjectId(2002L);

        assertNotNull(examSubjectMapper.insert(inA));
        assertNotNull(examSubjectMapper.insert(inB),
                "唯一键包含 project_id，不同项目应当允许同编码");
    }

    @Test
    @DisplayName("逻辑删除后查不到")
    void logicDeleteHidesRow() {
        ExamSubject entity = subject("DEL-01", "待删除科目");
        examSubjectMapper.insert(entity);

        assertEquals(1, examSubjectMapper.deleteById(entity.getId()));
        assertNull(examSubjectMapper.selectById(entity.getId()),
                "逻辑删除后 selectById 应返回 null");
    }

    @Test
    @DisplayName("按项目筛选 + 名称/编码模糊搜索的 OR 分组正确")
    void filterByProjectAndKeyword() {
        ExamSubject target = subject("FILTER-01", "目标科目");
        target.setProjectId(3001L);
        examSubjectMapper.insert(target);

        ExamSubject other = subject("FILTER-01", "其他项目科目");
        other.setProjectId(3002L);
        examSubjectMapper.insert(other);

        // 只按编码搜、不限项目：两条都命中
        LambdaQueryWrapper<ExamSubject> byCode = new LambdaQueryWrapper<ExamSubject>()
                .like(ExamSubject::getCode, "FILTER-01");
        assertEquals(2, examSubjectMapper.selectList(byCode).size());

        // 加项目条件 + OR 分组：只剩一条。
        // 若 and(...) 漏写括号，条件会变成
        //   project_id = 3001 AND code LIKE ? OR name LIKE ?
        // 其他项目的记录会被 OR 分支带出来
        LambdaQueryWrapper<ExamSubject> scoped = new LambdaQueryWrapper<ExamSubject>()
                .eq(ExamSubject::getProjectId, 3001L)
                .and(w -> w.like(ExamSubject::getCode, "FILTER-01")
                        .or()
                        .like(ExamSubject::getName, "目标"));
        List<ExamSubject> result = examSubjectMapper.selectList(scoped);
        assertEquals(1, result.size(), "项目条件必须与关键字 OR 分组正确组合");
        assertEquals(target.getId(), result.get(0).getId());
    }

    @Test
    @DisplayName("其他字段仍是「null 不覆盖」——它们没有配 ALWAYS")
    void updateByIdKeepsOtherFields() {
        ExamSubject entity = subject("KEEP-01", "原始名称");
        entity.setDescription("原始描述");
        entity.setStatus("ENABLED");
        examSubjectMapper.insert(entity);

        ExamSubject patch = new ExamSubject();
        patch.setId(entity.getId());
        patch.setName("新名称");
        patch.setDescription("原始描述");   // 全量表单语义：调用方必须带上想保留的描述

        assertEquals(1, examSubjectMapper.updateById(patch));

        ExamSubject loaded = examSubjectMapper.selectById(entity.getId());
        assertEquals("新名称", loaded.getName());
        assertEquals("KEEP-01", loaded.getCode(), "未传的编码不应被清空");
        assertEquals("ENABLED", loaded.getStatus(), "未传的状态不应被清空");
        assertEquals("原始描述", loaded.getDescription());
    }

    @Test
    @DisplayName("description 配了 ALWAYS：传 null 会真正清空")
    void descriptionNullClears() {
        ExamSubject entity = subject("UPD-DESC", "描述清空测试");
        entity.setDescription("原始描述");
        examSubjectMapper.insert(entity);

        ExamSubject patch = new ExamSubject();
        patch.setId(entity.getId());
        patch.setDescription(null);

        assertEquals(1, examSubjectMapper.updateById(patch));
        assertNull(examSubjectMapper.selectById(entity.getId()).getDescription(),
                "配置了 FieldStrategy.ALWAYS，null 应能清空描述");
    }

    @Test
    @DisplayName("ALWAYS 的代价：只想改名字却漏传 description，会把它清空")
    void alwaysStrategyHasClearSideEffect() {
        ExamSubject entity = subject("SIDE-01", "副作用演示");
        entity.setDescription("运营辛苦写的描述");
        examSubjectMapper.insert(entity);

        // 模拟一处「只更新名称」的调用，没意识到 description 是 ALWAYS
        ExamSubject patch = new ExamSubject();
        patch.setId(entity.getId());
        patch.setName("改个名字");

        examSubjectMapper.updateById(patch);

        assertNull(examSubjectMapper.selectById(entity.getId()).getDescription(),
                "ALWAYS 策略下，漏传 description 等同于清空");
    }

    /** 构造一个最小可插入的科目（默认项目 1001） */
    private ExamSubject subject(String code, String name) {
        ExamSubject entity = new ExamSubject();
        entity.setProjectId(1001L);
        entity.setName(name);
        entity.setCode(code);
        entity.setStatus("ENABLED");
        return entity;
    }
}
