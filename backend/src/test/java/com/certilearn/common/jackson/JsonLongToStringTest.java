package com.certilearn.common.jackson;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.json.JsonTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link JsonLongToString} 的序列化行为测试。
 *
 * <p>用 {@code @JsonTest} 而不是 {@code @SpringBootTest}：只加载 Jackson 相关配置，
 * 不启动 Web 容器和数据源，毫秒级完成。</p>
 */
@JsonTest
class JsonLongToStringTest {

    @Autowired
    private ObjectMapper objectMapper;

    /**
     * 测试用的载体类，模拟 VO 里的 ID 与普通数值字段。
     */
    static class SampleVO {
        /** 主键，需要转字符串 */
        @JsonLongToString
        private Long id;

        /** 外键，需要转字符串 */
        @JsonLongToString
        private Long projectId;

        /** 排序列，必须保持数字 */
        private Integer sort;

        /** 总条数，必须保持数字 */
        private Long total;

        SampleVO(Long id, Long projectId, Integer sort, Long total) {
            this.id = id;
            this.projectId = projectId;
            this.sort = sort;
            this.total = total;
        }

        public Long getId() {
            return id;
        }

        public Long getProjectId() {
            return projectId;
        }

        public Integer getSort() {
            return sort;
        }

        public Long getTotal() {
            return total;
        }
    }

    @Test
    @DisplayName("标注 @JsonLongToString 的 Long 输出为带引号的字符串")
    void longSerializedAsString() throws Exception {
        // 19 位雪花 ID，超出 JS Number.MAX_SAFE_INTEGER
        SampleVO vo = new SampleVO(1837462910384762883L, 1837462910384762884L, 10, 12345L);

        String json = objectMapper.writeValueAsString(vo);

        assertTrue(json.contains("\"id\":\"1837462910384762883\""),
                "id 应是带引号的字符串，实际 JSON：" + json);
        assertTrue(json.contains("\"projectId\":\"1837462910384762884\""),
                "projectId 应是带引号的字符串，实际 JSON：" + json);
    }

    @Test
    @DisplayName("未标注的数值字段保持数字类型，不被误伤")
    void unannotatedNumbersStayNumeric() throws Exception {
        SampleVO vo = new SampleVO(1L, 2L, 10, 12345L);

        String json = objectMapper.writeValueAsString(vo);

        assertTrue(json.contains("\"sort\":10"), "sort 应为无引号的数字，实际 JSON：" + json);
        assertTrue(json.contains("\"total\":12345"), "total 应为无引号的数字，实际 JSON：" + json);
    }

    @Test
    @DisplayName("完整 JSON 形状与前端期望一致")
    void fullJsonShape() throws Exception {
        SampleVO vo = new SampleVO(1837462910384762883L, 1837462910384762884L, 10, 12345L);

        String json = objectMapper.writeValueAsString(vo);

        assertEquals(
                "{\"id\":\"1837462910384762883\",\"projectId\":\"1837462910384762884\","
                        + "\"sort\":10,\"total\":12345}",
                json);
    }
}
