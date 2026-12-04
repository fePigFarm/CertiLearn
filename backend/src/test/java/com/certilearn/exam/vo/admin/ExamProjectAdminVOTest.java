package com.certilearn.exam.vo.admin;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link ExamProjectAdminVO} 的序列化契约测试。
 *
 * <p>不起 Spring 容器，用<b>手工对齐 Spring Boot 行为</b>的 {@link ObjectMapper} 验证。
 * 目的是锁定三件事：</p>
 * <ol>
 *   <li>ID 字段是字符串，不会让前端丢失精度</li>
 *   <li>数值字段仍是数字，前端可参与运算</li>
 *   <li>响应里不含 {@code deleted} 这类内部字段</li>
 * </ol>
 */
class ExamProjectAdminVOTest {

    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        // 关掉时间戳输出。手建 ObjectMapper 时默认把 LocalDateTime 序列化成数组
        // （[2026,12,4,15,30]），而 Spring Boot 自动配置的 ObjectMapper 会关闭该特性，
        // 输出 ISO-8601 字符串（"2026-12-04T15:30:00"）。此处对齐 Spring Boot 的行为，
        // 否则测试通过但线上输出不同，等于在验证一个假环境。
        objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    }

    @Test
    @DisplayName("ID 类字段序列化为字符串，避免 JS 精度丢失")
    void idFieldsSerializedAsString() throws Exception {
        ExamProjectAdminVO vo = new ExamProjectAdminVO();
        vo.setId(1837462910384762883L);
        vo.setCreatedBy(1837462910384762884L);

        String json = objectMapper.writeValueAsString(vo);

        assertTrue(json.contains("\"id\":\"1837462910384762883\""),
                "id 应为字符串，实际：" + json);
        assertTrue(json.contains("\"createdBy\":\"1837462910384762884\""),
                "createdBy 应为字符串，实际：" + json);
    }

    @Test
    @DisplayName("普通数值字段保持数字类型")
    void numericFieldsStayNumeric() throws Exception {
        ExamProjectAdminVO vo = new ExamProjectAdminVO();
        vo.setMainYear(2026);
        vo.setSort(10);

        String json = objectMapper.writeValueAsString(vo);

        assertTrue(json.contains("\"mainYear\":2026"),
                "mainYear 应为数字，实际：" + json);
        assertTrue(json.contains("\"sort\":10"),
                "sort 应为数字，实际：" + json);
    }

    @Test
    @DisplayName("VO 不含 deleted 字段")
    void noDeletedField() throws Exception {
        ExamProjectAdminVO vo = new ExamProjectAdminVO();
        vo.setId(1L);
        vo.setName("一级建造师");

        String json = objectMapper.writeValueAsString(vo);

        assertFalse(json.contains("deleted"), "响应中不应出现 deleted 字段，实际：" + json);
    }

    @Test
    @DisplayName("时间字段序列化为 ISO-8601 字符串，与 Spring Boot 默认行为一致")
    void timeFieldsSerialized() throws Exception {
        ExamProjectAdminVO vo = new ExamProjectAdminVO();
        vo.setCreatedAt(LocalDateTime.of(2026, 12, 4, 15, 30, 0));

        String json = objectMapper.writeValueAsString(vo);

        assertTrue(json.contains("2026-12-04T15:30:00"),
                "createdAt 应为 ISO-8601 字符串，实际：" + json);
    }
}
