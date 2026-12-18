package com.certilearn.exam.controller.admin;

import com.certilearn.exam.dto.ExamYearSubjectSaveDTO;
import com.certilearn.support.AuthMockMvc;
import com.certilearn.system.service.AuthService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * {@link ExamYearSubjectAdminController} 的 HTTP 契约测试。
 *
 * <p>穿过真实 Controller、参数绑定、校验、Service、XML 与 MySQL。
 * 重点是验证「平铺路径 + 筛选参数」这个设计能同时服务两种查询方向：</p>
 * <ul>
 *   <li>{@code ?projectYearId=} 从年度下钻</li>
 *   <li>{@code ?subjectId=} 反查某门课被哪些年度开过</li>
 * </ul>
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ExamYearSubjectAdminControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private AuthService authService;

    /** 自动携带 JWT 的 MockMvc。认证本身由 JwtAuthenticationFilterTest 覆盖 */
    private AuthMockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = new AuthMockMvc(mockMvc, authService);
    }

    @Autowired
    private ObjectMapper json;
    @Autowired
    private JdbcTemplate jdbc;

    @Test
    @DisplayName("完整生命周期：创建返回字符串ID，列表/详情带出项目名与年度")
    void crudLifecycle() throws Exception {
        Fixture f = fixture("一级建造师", 2026, "建设工程经济");

        // 创建
        ExamYearSubjectSaveDTO form = form(f, "建设工程经济（2026版）", false);
        form.setDescription("待清空");
        String created = mvc.perform(post("/api/exam/year-subjects").contextPath("/api")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(form)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").isString())
                .andReturn().getResponse().getContentAsString();
        JsonNode id = json.readTree(created).get("data");
        assertTrue(id.asText().length() > 15, "雪花ID应为长字符串");

        // 列表：按年度下钻
        mvc.perform(get("/api/exam/year-subjects").contextPath("/api")
                        .param("projectYearId", f.yearId.toString()))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.list[0].id").value(id.asText()))
                .andExpect(jsonPath("$.data.list[0].examYear").value(2026))
                .andExpect(jsonPath("$.data.list[0].projectName").value("一级建造师"))
                .andExpect(jsonPath("$.data.list[0].subjectName").value("建设工程经济"))
                .andExpect(jsonPath("$.data.list[0].nameSnapshot").value("建设工程经济（2026版）"))
                .andExpect(jsonPath("$.data.list[0].specialtyLabel").value("公共科目"));

        // 反查：这门课被哪些年度开过（同一接口，换筛选参数）
        mvc.perform(get("/api/exam/year-subjects").contextPath("/api")
                        .param("subjectId", f.subjectId.toString()))
                .andExpect(jsonPath("$.data.total").value(1));

        // 详情
        mvc.perform(get("/api/exam/year-subjects/" + id.asText()).contextPath("/api"))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.projectName").value("一级建造师"));

        // 修改：省略 description → 清空
        ObjectNode body = json.valueToTree(form);
        body.remove("description");
        body.put("nameSnapshot", "改名后的快照");
        mvc.perform(put("/api/exam/year-subjects/" + id.asText()).contextPath("/api")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(body)))
                .andExpect(jsonPath("$.code").value(200));

        mvc.perform(get("/api/exam/year-subjects/" + id.asText()).contextPath("/api"))
                .andExpect(jsonPath("$.data.nameSnapshot").value("改名后的快照"))
                .andExpect(jsonPath("$.data.description").isEmpty());

        // 删除
        mvc.perform(delete("/api/exam/year-subjects/" + id.asText()).contextPath("/api"))
                .andExpect(jsonPath("$.code").value(200));
        mvc.perform(get("/api/exam/year-subjects/" + id.asText()).contextPath("/api"))
                .andExpect(jsonPath("$.code").value(404));
    }

    @Test
    @DisplayName("跨项目组合返回 409，提示说明原因")
    void crossProjectReturns409() throws Exception {
        Fixture a = fixture("一级建造师", 2026, "建设工程经济");
        Fixture b = fixture("注册会计师", 2026, "审计");

        ExamYearSubjectSaveDTO bad = form(a, "审计", false);
        bad.setSubjectId(b.subjectId);

        mvc.perform(post("/api/exam/year-subjects").contextPath("/api")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(bad)))
                .andExpect(jsonPath("$.code").value(409));
    }

    @Test
    @DisplayName("重复添加同一门课返回 409，且只保留一条")
    void duplicateReturns409() throws Exception {
        Fixture f = fixture("一级建造师", 2026, "建设工程经济");
        byte[] body = json.writeValueAsBytes(form(f, "建设工程经济", false));

        mvc.perform(post("/api/exam/year-subjects").contextPath("/api")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(jsonPath("$.code").value(200));

        mvc.perform(post("/api/exam/year-subjects").contextPath("/api")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(jsonPath("$.code").value(409));

        mvc.perform(get("/api/exam/year-subjects").contextPath("/api")
                        .param("projectYearId", f.yearId.toString()))
                .andExpect(jsonPath("$.data.total").value(1));
    }

    @Test
    @DisplayName("被专业引用时删除返回 409")
    void deleteBlockedBySpecialty() throws Exception {
        Fixture f = fixture("一级建造师", 2026, "专业工程管理与实务");
        String created = mvc.perform(post("/api/exam/year-subjects").contextPath("/api")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(form(f, "专业实务", true))))
                .andExpect(jsonPath("$.code").value(200))
                .andReturn().getResponse().getContentAsString();
        String id = json.readTree(created).get("data").asText();

        jdbc.update("""
                INSERT INTO exam_specialty (id, year_subject_id, name, code, status)
                VALUES (?, ?, '建筑工程', 'BUILDING', 'ENABLED')
                """, Math.abs(UUID.randomUUID().getMostSignificantBits()), Long.valueOf(id));

        mvc.perform(delete("/api/exam/year-subjects/" + id).contextPath("/api"))
                .andExpect(jsonPath("$.code").value(409));
    }

    @Test
    @DisplayName("参数校验：非法分页、非法路径ID、缺字段都返回业务码 400")
    void validationFailures() throws Exception {
        String[][] badQuery = {
                {"pageNum", "0"},
                {"pageSize", "101"},
                {"projectYearId", "-1"}
        };
        for (String[] param : badQuery) {
            mvc.perform(get("/api/exam/year-subjects").contextPath("/api").param(param[0], param[1]))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(400));
        }

        for (String id : new String[]{"0", "-5", "abc"}) {
            mvc.perform(get("/api/exam/year-subjects/" + id).contextPath("/api"))
                    .andExpect(jsonPath("$.code").value(400));
        }

        mvc.perform(post("/api/exam/year-subjects").contextPath("/api")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    @DisplayName("isSpecialty=false 是合法筛选值，不能被当成「不传」")
    void falseSpecialtyIsValidFilter() throws Exception {
        Fixture f = fixture("一级建造师", 2026, "建设工程经济");
        mvc.perform(post("/api/exam/year-subjects").contextPath("/api")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(form(f, "公共课", false))))
                .andExpect(jsonPath("$.code").value(200));

        mvc.perform(get("/api/exam/year-subjects").contextPath("/api")
                        .param("projectYearId", f.yearId.toString())
                        .param("isSpecialty", "false"))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.list[0].specialtyLabel").value("公共科目"));

        mvc.perform(get("/api/exam/year-subjects").contextPath("/api")
                        .param("projectYearId", f.yearId.toString())
                        .param("isSpecialty", "true"))
                .andExpect(jsonPath("$.data.total").value(0));
    }

    @Test
    @DisplayName("不存在的记录：详情/修改/删除都返回 404")
    void missingRecordReturns404() throws Exception {
        mvc.perform(get("/api/exam/year-subjects/1").contextPath("/api"))
                .andExpect(jsonPath("$.code").value(404));

        Fixture f = fixture("一级建造师", 2026, "建设工程经济");
        mvc.perform(put("/api/exam/year-subjects/1").contextPath("/api")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(form(f, "x", false))))
                .andExpect(jsonPath("$.code").value(404));

        mvc.perform(delete("/api/exam/year-subjects/1").contextPath("/api"))
                .andExpect(jsonPath("$.code").value(404));
    }

    // ================= 工具方法 =================

    private record Fixture(Long projectId, Long yearId, Long subjectId) {
    }

    private Fixture fixture(String projectName, int examYear, String subjectName) {
        Long projectId = Math.abs(UUID.randomUUID().getMostSignificantBits());
        jdbc.update("INSERT INTO exam_project (id,name,code,sort,status) VALUES (?,?,?,0,'ENABLED')",
                projectId, projectName, "P-" + projectId);

        Long yearId = Math.abs(UUID.randomUUID().getMostSignificantBits());
        jdbc.update("""
                INSERT INTO exam_project_year (id,project_id,exam_year,enrollment_status,display_status)
                VALUES (?,?,?,'NOT_STARTED','ENABLED')
                """, yearId, projectId, examYear);

        Long subjectId = Math.abs(UUID.randomUUID().getMostSignificantBits());
        jdbc.update("INSERT INTO exam_subject (id,project_id,name,status) VALUES (?,?,?,'ENABLED')",
                subjectId, projectId, subjectName);

        return new Fixture(projectId, yearId, subjectId);
    }

    private ExamYearSubjectSaveDTO form(Fixture f, String snapshot, boolean specialty) {
        ExamYearSubjectSaveDTO form = new ExamYearSubjectSaveDTO();
        form.setProjectYearId(f.yearId);
        form.setSubjectId(f.subjectId);
        form.setNameSnapshot(snapshot);
        form.setSort(0);
        form.setIsSpecialty(specialty);
        form.setStatus("ENABLED");
        return form;
    }
}
