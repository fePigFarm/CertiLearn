package com.certilearn.exam.controller.admin;

import com.certilearn.exam.dto.ExamSpecialtySaveDTO;
import com.certilearn.support.AuthMockMvc;
import com.certilearn.system.service.AuthService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
 * {@link ExamSpecialtyAdminController} 的 HTTP 契约测试。
 *
 * <p>穿过真实 Controller、参数绑定、校验、Service、XML 与 MySQL。
 * 与 Service 测试的分工：Service 测业务规则，这里测「接口能不能被正确调用」——
 * 路由、参数名、返回结构、错误码透传。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ExamSpecialtyAdminControllerTest {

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
    @DisplayName("完整生命周期：创建返回字符串ID，列表/详情带出父级信息")
    void crudLifecycle() throws Exception {
        Long yearSubjectId = specialtyYearSubject("一级建造师", 2026, "专业工程管理与实务");

        // 创建
        String created = mvc.perform(post("/api/exam/specialties").contextPath("/api")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(form(yearSubjectId, "建筑工程", "BUILDING"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").isString())
                .andReturn().getResponse().getContentAsString();
        JsonNode id = json.readTree(created).get("data");
        assertTrue(id.asText().length() > 15, "雪花ID应为长字符串");

        // 列表：按年度科目下钻
        mvc.perform(get("/api/exam/specialties").contextPath("/api")
                        .param("yearSubjectId", yearSubjectId.toString()))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.list[0].id").value(id.asText()))
                .andExpect(jsonPath("$.data.list[0].name").value("建筑工程"))
                .andExpect(jsonPath("$.data.list[0].code").value("BUILDING"))
                .andExpect(jsonPath("$.data.list[0].yearSubjectName").value("专业工程管理与实务"))
                .andExpect(jsonPath("$.data.list[0].projectName").value("一级建造师"))
                .andExpect(jsonPath("$.data.list[0].examYear").value(2026))
                .andExpect(jsonPath("$.data.list[0].yearSubjectIsSpecialty").value(true));

        // 详情
        mvc.perform(get("/api/exam/specialties/" + id.asText()).contextPath("/api"))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.name").value("建筑工程"));

        // 修改
        mvc.perform(put("/api/exam/specialties/" + id.asText()).contextPath("/api")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(form(yearSubjectId, "建筑工程（改名）", "BUILDING"))))
                .andExpect(jsonPath("$.code").value(200));

        mvc.perform(get("/api/exam/specialties/" + id.asText()).contextPath("/api"))
                .andExpect(jsonPath("$.data.name").value("建筑工程（改名）"));

        // 删除
        mvc.perform(delete("/api/exam/specialties/" + id.asText()).contextPath("/api"))
                .andExpect(jsonPath("$.code").value(200));
        mvc.perform(get("/api/exam/specialties/" + id.asText()).contextPath("/api"))
                .andExpect(jsonPath("$.code").value(404));
    }

    @Test
    @DisplayName("挂到公共科目下返回 409，提示说明原因")
    void publicSubjectReturns409() throws Exception {
        Long publicSubjectId = specialtyYearSubject("一级建造师", 2026, "建设工程经济");
        // 该 fixture 建的是公共科目（is_specialty=0）
        jdbc.update("UPDATE exam_year_subject SET is_specialty = 0 WHERE id = ?", publicSubjectId);

        mvc.perform(post("/api/exam/specialties").contextPath("/api")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(form(publicSubjectId, "建筑工程", "BUILDING"))))
                .andExpect(jsonPath("$.code").value(409));
    }

    @Test
    @DisplayName("同科目下编码重复返回 409，且只保留一条")
    void duplicateCodeReturns409() throws Exception {
        Long yearSubjectId = specialtyYearSubject("一级建造师", 2026, "专业工程管理与实务");
        byte[] body = json.writeValueAsBytes(form(yearSubjectId, "建筑工程", "DUP"));

        mvc.perform(post("/api/exam/specialties").contextPath("/api")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(jsonPath("$.code").value(200));

        mvc.perform(post("/api/exam/specialties").contextPath("/api")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(jsonPath("$.code").value(409));

        mvc.perform(get("/api/exam/specialties").contextPath("/api")
                        .param("yearSubjectId", yearSubjectId.toString()))
                .andExpect(jsonPath("$.data.total").value(1));
    }

    @Test
    @DisplayName("删除后可以重新添加同编码专业（active_unique 生效）")
    void canRecreateAfterDelete() throws Exception {
        Long yearSubjectId = specialtyYearSubject("一级建造师", 2026, "专业工程管理与实务");
        byte[] body = json.writeValueAsBytes(form(yearSubjectId, "建筑工程", "RECREATE"));

        String first = mvc.perform(post("/api/exam/specialties").contextPath("/api")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn().getResponse().getContentAsString();
        String firstId = json.readTree(first).get("data").asText();

        mvc.perform(delete("/api/exam/specialties/" + firstId).contextPath("/api"))
                .andExpect(jsonPath("$.code").value(200));

        // 旧唯一索引（不含 deleted）会在这里返回 409
        mvc.perform(post("/api/exam/specialties").contextPath("/api")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(jsonPath("$.code").value(200));
    }

    @Test
    @DisplayName("参数校验：非法分页、非法路径ID、缺字段都返回业务码 400")
    void validationFailures() throws Exception {
        String[][] badQuery = {
                {"pageNum", "0"},
                {"pageSize", "101"},
                {"yearSubjectId", "-1"}
        };
        for (String[] param : badQuery) {
            mvc.perform(get("/api/exam/specialties").contextPath("/api").param(param[0], param[1]))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(400));
        }

        for (String id : new String[]{"0", "-5", "abc"}) {
            mvc.perform(get("/api/exam/specialties/" + id).contextPath("/api"))
                    .andExpect(jsonPath("$.code").value(400));
        }

        mvc.perform(post("/api/exam/specialties").contextPath("/api")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    @DisplayName("不存在的记录：详情/修改/删除都返回 404")
    void missingRecordReturns404() throws Exception {
        mvc.perform(get("/api/exam/specialties/1").contextPath("/api"))
                .andExpect(jsonPath("$.code").value(404));

        Long yearSubjectId = specialtyYearSubject("一级建造师", 2026, "专业工程管理与实务");
        mvc.perform(put("/api/exam/specialties/1").contextPath("/api")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(form(yearSubjectId, "建筑工程", "B"))))
                .andExpect(jsonPath("$.code").value(404));

        mvc.perform(delete("/api/exam/specialties/1").contextPath("/api"))
                .andExpect(jsonPath("$.code").value(404));
    }

    @Test
    @DisplayName("关键字跨科目搜索：同一接口既能下钻也能全局搜")
    void keywordSearchAcrossSubjects() throws Exception {
        String token = "CK" + UUID.randomUUID().toString().substring(0, 8);
        Long subjectA = specialtyYearSubject("一级建造师", 2026, "专业工程管理与实务");
        Long subjectB = specialtyYearSubject("二级建造师", 2026, "专业工程管理与实务");

        mvc.perform(post("/api/exam/specialties").contextPath("/api")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(form(subjectA, token + "A", "A-" + token))))
                .andExpect(jsonPath("$.code").value(200));
        mvc.perform(post("/api/exam/specialties").contextPath("/api")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(form(subjectB, token + "B", "B-" + token))))
                .andExpect(jsonPath("$.code").value(200));

        // 全局搜：两条都命中
        mvc.perform(get("/api/exam/specialties").contextPath("/api").param("keyword", token))
                .andExpect(jsonPath("$.data.total").value(2));

        // 加科目条件：只剩一条
        mvc.perform(get("/api/exam/specialties").contextPath("/api")
                        .param("keyword", token)
                        .param("yearSubjectId", subjectA.toString()))
                .andExpect(jsonPath("$.data.total").value(1));
    }

    // ================= 工具方法 =================

    /**
     * 造一条「专业科目」的完整父级链路，返回 yearSubjectId。
     */
    private Long specialtyYearSubject(String projectName, int examYear, String subjectName) {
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

        Long yearSubjectId = Math.abs(UUID.randomUUID().getMostSignificantBits());
        jdbc.update("""
                INSERT INTO exam_year_subject
                    (id,project_year_id,subject_id,name_snapshot,sort,is_specialty,status)
                VALUES (?,?,?,?,0,1,'ENABLED')
                """, yearSubjectId, yearId, subjectId, subjectName);

        return yearSubjectId;
    }

    private ExamSpecialtySaveDTO form(Long yearSubjectId, String name, String code) {
        ExamSpecialtySaveDTO form = new ExamSpecialtySaveDTO();
        form.setYearSubjectId(yearSubjectId);
        form.setName(name);
        form.setCode(code);
        form.setStatus("ENABLED");
        return form;
    }
}
