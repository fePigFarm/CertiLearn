package com.certilearn.exam.controller.admin;

import com.certilearn.exam.dto.ExamProjectSaveDTO;
import com.certilearn.exam.dto.ExamProjectYearSaveDTO;
import com.certilearn.exam.service.ExamProjectService;
import com.certilearn.support.AuthMockMvc;
import com.certilearn.system.service.AuthService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.hamcrest.Matchers.nullValue;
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

    /**
     * 前端列表页依赖的三个派生字段。
     *
     * <p>这三个字段前端<b>无法自行计算</b>，只能照抄后端返回值，所以必须锁住：</p>
     * <ol>
     *   <li>{@code enrollmentStatusLabel}：列表展示「进行中」这类中文，
     *       前端优先用后端值，前端映射只做兜底</li>
     *   <li>{@code isMainYear}：决定是否显示「主推」标签，
     *       需要拿项目 {@code mainYear} 比对，前端拿不到</li>
     *   <li>{@code projectName} 在项目被删除后为 {@code null}：
     *       前端据此显示「已删除项目」</li>
     * </ol>
     */
    @Test
    void listExposesFieldsNeededByFrontend() throws Exception {
        ExamProjectSaveDTO projectForm = new ExamProjectSaveDTO();
        projectForm.setName("派生字段项目");
        projectForm.setCode("DERIVED-" + UUID.randomUUID().toString().substring(0, 8));
        projectForm.setSort(0);
        projectForm.setStatus("ENABLED");
        // 主推年度设为 2026，与下面的年度记录同年
        projectForm.setMainYear(2026);
        Long project = projects.create(projectForm);

        ExamProjectYearSaveDTO form = form(project);
        form.setExamYear(2026);
        form.setEnrollmentStatus("IN_PROGRESS");
        mvc.perform(post("/api/exam/years").contextPath("/api")
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(form)))
                .andExpect(jsonPath("$.code").value(200));

        mvc.perform(get("/api/exam/years").contextPath("/api").param("projectId", project.toString()))
                .andExpect(jsonPath("$.code").value(200))
                // 前端直接展示这个中文，不打前端映射表
                .andExpect(jsonPath("$.data.list[0].enrollmentStatusLabel").value("进行中"))
                .andExpect(jsonPath("$.data.list[0].enrollmentStatus").value("IN_PROGRESS"))
                // 2026 == project.mainYear，前端据此显示「主推」标签
                .andExpect(jsonPath("$.data.list[0].isMainYear").value(true))
                .andExpect(jsonPath("$.data.list[0].examYear").value(2026))
                .andExpect(jsonPath("$.data.list[0].projectName").value("派生字段项目"));
    }

    /**
     * 项目被逻辑删除后，年度记录仍可查询，但项目名称为 null。
     *
     * <p>前端据此显示「已删除项目」而不是空白——空白会让运营以为页面出错。
     * 这条行为容易在后续重构 JOIN 条件时被破坏（例如误把
     * {@code p.deleted = 0} 从 ON 挪到 WHERE），所以单独锁住。</p>
     */
    @Test
    void deletedProjectYieldsNullNameButKeepsYear() throws Exception {
        Long project = project();
        ExamProjectYearSaveDTO form = form(project);
        mvc.perform(post("/api/exam/years").contextPath("/api")
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(form)))
                .andExpect(jsonPath("$.code").value(200));

        projects.delete(project);

        mvc.perform(get("/api/exam/years").contextPath("/api").param("projectId", project.toString()))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.total").value(1))
                // Jackson 配的是 default-property-inclusion: always，
                // 所以字段存在但值为 null，前端用 !row.projectName 判断
                .andExpect(jsonPath("$.data.list[0].projectName").value(nullValue()))
                .andExpect(jsonPath("$.data.list[0].examYear").value(2026));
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
