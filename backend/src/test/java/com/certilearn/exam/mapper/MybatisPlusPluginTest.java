package com.certilearn.exam.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.certilearn.exam.entity.ExamProject;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 分页插件与防全表攻击插件的集成测试。
 *
 * <p>这两个插件最危险的地方是"没注册也不报错"——功能静默失效。
 * 所以必须有测试证明它们真的在工作，否则等写列表页时才发现分页无效，排查成本极高。</p>
 */
@SpringBootTest
@Transactional
class MybatisPlusPluginTest {

    @Autowired
    private ExamProjectMapper examProjectMapper;

    @Test
    @DisplayName("分页插件生效：total 正确、每页条数被限制、总数单独统计")
    void paginationWorks() {
        // 插入 25 条，为分页提供足够数据
        for (int i = 1; i <= 25; i++) {
            ExamProject entity = new ExamProject();
            entity.setName("分页测试项目-" + i);
            entity.setCode("PG-" + i);
            entity.setSort(i);
            entity.setStatus("ENABLED");
            examProjectMapper.insert(entity);
        }

        LambdaQueryWrapper<ExamProject> wrapper = new LambdaQueryWrapper<ExamProject>()
                .orderByAsc(ExamProject::getSort);

        Page<ExamProject> page1 = examProjectMapper.selectPage(new Page<>(1, 10), wrapper);

        // 如果没有注册分页插件，total 会是 0，records 会是全部 25 条
        assertEquals(25L, page1.getTotal(), "分页插件未生效时 total 为 0");
        assertEquals(10, page1.getRecords().size(), "第一页应返回 10 条");
        assertEquals(3L, page1.getPages(), "25 条数据每页 10 条应为 3 页");
        assertEquals(1L, page1.getCurrent());

        Page<ExamProject> page3 = examProjectMapper.selectPage(new Page<>(3, 10), wrapper);
        assertEquals(5, page3.getRecords().size(), "第三页应只剩 5 条");
    }

    @Test
    @DisplayName("分页 maxLimit 生效：pageSize 超上限时被截断")
    void paginationMaxLimit() {
        Page<ExamProject> page = examProjectMapper.selectPage(new Page<>(1, 99999),
                new LambdaQueryWrapper<>());
        // maxLimit 设为 500，请求 99999 应被截断
        assertEquals(500L, page.getSize(), "pageSize 应被 maxLimit 截断为 500");
    }

    @Test
    @DisplayName("防全表更新生效：没有 WHERE 的 UPDATE 被拦截")
    void blockAttackOnUpdate() {
        ExamProject patch = new ExamProject();
        patch.setStatus("DISABLED");

        // update(null, wrapper) 中 wrapper 无任何条件 → 全表更新
        Exception e = assertThrows(Exception.class, () ->
                examProjectMapper.update(patch, new LambdaQueryWrapper<>()));
        assertTrue(e.getMessage().contains("Prohibition of table update operation")
                        || e.getMessage().contains("BlockAttack"),
                "异常信息应来自 BlockAttackInnerInterceptor，实际为：" + e.getMessage());
    }

    @Test
    @DisplayName("防全表删除生效：没有 WHERE 的 DELETE 被拦截")
    void blockAttackOnDelete() {
        Exception e = assertThrows(Exception.class, () ->
                examProjectMapper.delete(new LambdaQueryWrapper<>()));
        assertTrue(e.getMessage().contains("Prohibition of table update operation")
                        || e.getMessage().contains("BlockAttack"),
                "异常信息应来自 BlockAttackInnerInterceptor，实际为：" + e.getMessage());
    }

    @Test
    @DisplayName("带 WHERE 的更新不受防全表插件影响")
    void normalUpdateStillWorks() {
        ExamProject entity = new ExamProject();
        entity.setName("正常更新测试");
        entity.setCode("NORMAL-01");
        entity.setSort(1);
        entity.setStatus("ENABLED");
        examProjectMapper.insert(entity);

        ExamProject patch = new ExamProject();
        patch.setStatus("DISABLED");

        int rows = examProjectMapper.update(patch, new LambdaQueryWrapper<ExamProject>()
                .eq(ExamProject::getId, entity.getId()));
        assertEquals(1, rows, "带 WHERE 条件的更新应正常执行");

        ExamProject loaded = examProjectMapper.selectById(entity.getId());
        assertEquals("DISABLED", loaded.getStatus());
    }
}
