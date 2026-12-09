package com.certilearn.exam.controller.admin;

import com.certilearn.exam.dto.ExamProjectSaveDTO;
import com.certilearn.exam.dto.ExamProjectYearSaveDTO;
import com.certilearn.exam.service.ExamProjectService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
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

/** 穿过真实 Controller、校验、Service、XML 和 MySQL，验证 HTTP 契约。 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ExamProjectYearAdminControllerTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper json;
    @Autowired
    private ExamProjectService projects;

    @Test
    void flatRoutesSupportCrudAndStringIds() throws Exception {
        Long project = project();
        ExamProjectYearSaveDTO form = form(project);
        form.setDescription("待清空");
        String response = mvc.perform(post("/api/exam/years").contextPath("/api")
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(form)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").isString())
                .andReturn().getResponse().getContentAsString();
        JsonNode id = json.readTree(response).get("data");
        assertTrue(id.asText().length() > 15);

        mvc.perform(get("/api/exam/years").contextPath("/api")
                        .param("projectId", project.toString()).param("pageSize", "1"))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.pageNum").value(1))
                .andExpect(jsonPath("$.data.pageSize").value(1))
                .andExpect(jsonPath("$.data.list[0].id").value(id.asText()))
                .andExpect(jsonPath("$.data.list[0].projectId").value(project.toString()))
                .andExpect(jsonPath("$.data.list[0].projectName").value("HTTP年度测试"));

        ObjectNode body = json.valueToTree(form);
        body.remove("description");
        mvc.perform(put("/api/exam/years/" + id.asText()).contextPath("/api")
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(body)))
                .andExpect(jsonPath("$.code").value(200));
        mvc.perform(get("/api/exam/years/" + id.asText()).contextPath("/api"))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.description").isEmpty());
        mvc.perform(delete("/api/exam/years/" + id.asText()).contextPath("/api"))
                .andExpect(jsonPath("$.code").value(200));
        mvc.perform(get("/api/exam/years/" + id.asText()).contextPath("/api"))
                .andExpect(jsonPath("$.code").value(404));
    }

    @Test
    void invalidPaginationAndFiltersReturnBusiness400() throws Exception {
        String[][] invalid = {
                {"pageNum", "0"}, {"pageSize", "101"}, {"pageSize", ""},
                {"projectId", "-1"}, {"examYear", "1999"},
                {"enrollmentStatus", "TYPO"}, {"displayStatus", "TYPO"}
        };
        for (String[] param : invalid) {
            mvc.perform(get("/api/exam/years").contextPath("/api").param(param[0], param[1]))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(400));
        }
    }

    @Test
    void invalidBodyAndPathAreRejected() throws Exception {
        mvc.perform(post("/api/exam/years").contextPath("/api")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(jsonPath("$.code").value(400));
        ExamProjectYearSaveDTO form = form(project());
        form.setEnrollmentStatus(" ");
        mvc.perform(post("/api/exam/years").contextPath("/api")
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(form)))
                .andExpect(jsonPath("$.code").value(400));
        for (String id : new String[]{"0", "-1", "not-a-number"}) {
            mvc.perform(get("/api/exam/years/" + id).contextPath("/api"))
                    .andExpect(jsonPath("$.code").value(400));
        }
    }

    @Test
    void duplicateCreateReturns409AndKeepsSingleActiveRecord() throws Exception {
        Long project = project();
        byte[] body = json.writeValueAsBytes(form(project));
        mvc.perform(post("/api/exam/years").contextPath("/api")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(jsonPath("$.code").value(200));
        mvc.perform(post("/api/exam/years").contextPath("/api")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(jsonPath("$.code").value(409));
        mvc.perform(get("/api/exam/years").contextPath("/api").param("projectId", project.toString()))
                .andExpect(jsonPath("$.data.total").value(1));
    }

    private Long project() {
        ExamProjectSaveDTO form = new ExamProjectSaveDTO();
        form.setName("HTTP年度测试");
        form.setCode("HTTP-" + UUID.randomUUID().toString().substring(0, 12));
        form.setSort(0);
        form.setStatus("ENABLED");
        return projects.create(form);
    }

    private ExamProjectYearSaveDTO form(Long project) {
        ExamProjectYearSaveDTO form = new ExamProjectYearSaveDTO();
        form.setProjectId(project);
        form.setExamYear(2026);
        form.setEnrollmentStatus("NOT_STARTED");
        form.setDisplayStatus("ENABLED");
        return form;
    }
}
