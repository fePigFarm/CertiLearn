package com.certilearn.exam.service;

import com.certilearn.common.exception.BizException;
import com.certilearn.exam.dto.ExamProjectSaveDTO;
import com.certilearn.exam.dto.ExamProjectYearSaveDTO;
import com.certilearn.exam.mapper.ExamProjectYearMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 不加测试事务：线程使用不同连接，验证真实提交、等待和竞争。 */
@SpringBootTest
@Timeout(20)
class ExamProjectYearConcurrencyTest {

    @Autowired
    private ExamProjectYearService service;
    @Autowired
    private ExamProjectService projects;
    @Autowired
    private ExamProjectYearMapper mapper;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private TransactionTemplate transactions;

    private final List<Long> fixtures = new ArrayList<>();

    @AfterEach
    void cleanOwnCommittedFixtures() {
        for (Long project : fixtures) {
            jdbc.update("""
                    DELETE s FROM exam_year_subject s
                    JOIN exam_project_year y ON y.id = s.project_year_id WHERE y.project_id = ?
                    """, project);
            jdbc.update("DELETE FROM exam_project_year WHERE project_id = ?", project);
            jdbc.update("DELETE FROM exam_subject WHERE project_id = ?", project);
            jdbc.update("DELETE FROM exam_project WHERE id = ?", project);
        }
    }

    @Test
    void concurrentCreateProducesOnlyOneActiveYear() throws Exception {
        Long project = project();
        CountDownLatch start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> createAfter(start, project));
            var second = pool.submit(() -> createAfter(start, project));
            start.countDown();
            assertEquals(1, first.get(10, TimeUnit.SECONDS) + second.get(10, TimeUnit.SECONDS));
        }
        assertEquals(1, jdbc.queryForObject("""
                SELECT COUNT(*) FROM exam_project_year
                WHERE project_id = ? AND exam_year = 2026 AND deleted = 0
                """, Integer.class, project));
    }

    @Test
    void moveWaitsForLockedSubjectBindingThenRechecksReferences() throws Exception {
        Long source = project();
        Long target = project();
        Long year = service.create(form(source));
        CountDownLatch locked = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        CountDownLatch moving = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var binding = pool.submit(() -> transactions.executeWithoutResult(status -> {
                assertNotNull(mapper.selectActiveForUpdate(year));
                jdbc.update("INSERT INTO exam_subject (id, project_id, name) VALUES (?, ?, ?)",
                        year, source, "并发测试科目");
                jdbc.update("""
                        INSERT INTO exam_year_subject (id, project_year_id, subject_id, name_snapshot)
                        VALUES (?, ?, ?, ?)
                        """, year, year, year, "并发测试快照");
                locked.countDown();
                await(release);
            }));
            try {
                assertTrue(locked.await(5, TimeUnit.SECONDS));
                var move = pool.submit(() -> {
                    moving.countDown();
                    return assertThrows(BizException.class, () -> service.update(year, form(target)));
                });
                assertTrue(moving.await(5, TimeUnit.SECONDS));
                assertThrows(TimeoutException.class, () -> move.get(200, TimeUnit.MILLISECONDS),
                        "绑定事务尚未提交，修改应等待年度行锁");
                release.countDown();
                binding.get(10, TimeUnit.SECONDS);
                assertEquals(409, move.get(10, TimeUnit.SECONDS).getCode());
            } finally {
                release.countDown();
            }
        }
        assertEquals(source, service.detail(year).getProjectId());
    }

    private int createAfter(CountDownLatch start, Long project) {
        await(start);
        try {
            service.create(form(project));
            return 1;
        } catch (BizException e) {
            assertEquals(409, e.getCode());
            return 0;
        } catch (DuplicateKeyException e) {
            // 两个请求同时通过预检查时，由数据库唯一索引选出胜者。
            return 0;
        }
    }

    private Long project() {
        ExamProjectSaveDTO form = new ExamProjectSaveDTO();
        form.setName("并发验证");
        form.setCode("CON-" + UUID.randomUUID().toString().substring(0, 12));
        form.setSort(0);
        form.setStatus("ENABLED");
        Long id = projects.create(form);
        fixtures.add(id);
        return id;
    }

    private ExamProjectYearSaveDTO form(Long project) {
        ExamProjectYearSaveDTO form = new ExamProjectYearSaveDTO();
        form.setProjectId(project);
        form.setExamYear(2026);
        form.setEnrollmentStatus("NOT_STARTED");
        form.setDisplayStatus("ENABLED");
        return form;
    }

    private void await(CountDownLatch latch) {
        try {
            assertTrue(latch.await(5, TimeUnit.SECONDS), "等待并发测试信号超时");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
