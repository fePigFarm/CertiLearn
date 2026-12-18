package com.certilearn.exam.controller.admin;

import com.certilearn.exam.dto.ExamProjectSaveDTO;
import com.certilearn.exam.dto.ExamSubjectSaveDTO;
import com.certilearn.exam.service.ExamProjectService;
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
 * {@link ExamSubjectAdminController} 的 HTTP 契约测试。
 *
 * <p>穿过真实的 Controller、参数绑定、校验、Service、XML 和 MySQL。
 * 目的是验证"接口能不能被正确调用"，而 Service 测试只验证"业务规则对不对"。</p>
 *
 * <p>两者不能互相替代：Service 测试通过但路由写错、参数名对不上、返回结构变了，
 * 前端一样会挂。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ExamSubjectAdminControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private AuthService authService;

    /**
     * 自动携带 JWT 的 MockMvc。
     *
     * <p>接入 JWT 过滤器后，所有受保护接口都要求 Authorization 头。
     * 本类的关注点是「请求/响应契约」，不是认证，所以用包装类自动登录并带头。
     * 认证本身由 {@code JwtAuthenticationFilterTest} 专门覆盖。</p>
     */
    private AuthMockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = new AuthMockMvc(mockMvc, authService);
    }

    @Autowired
    private ObjectMapper json;
    @Autowired
    private ExamProjectService examProjectService;

    @Test
    @DisplayName("完整 CRUD：创建返回字符串ID，查询带项目名，可改可删")
    void crudLifecycle() throws Exception {
        Long projectId = createProject();

        // 创建
        ExamSubjectSaveDTO form = form(projectId, "建设工程经济", "HTTP-1");
        form.setDescription("待清空");
        String created = mvc.perform(post("/api/exam/subjects").contextPath("/api")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(form)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").isString())
                .andReturn().getResponse().getContentAsString();
        JsonNode id = json.readTree(created).get("data");
        assertTrue(id.asText().length() > 15, "雪花ID应为长字符串");

        // 列表：验证分页结构与项目名补查
        mvc.perform(get("/api/exam/subjects").contextPath("/api")
                        .param("projectId", projectId.toString()))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.list[0].id").value(id.asText()))
                .andExpect(jsonPath("$.data.list[0].name").value("建设工程经济"))
                .andExpect(jsonPath("$.data.list[0].projectId").value(projectId.toString()))
                .andExpect(jsonPath("$.data.list[0].projectName").value("科目HTTP测试"));

        // 详情
        mvc.perform(get("/api/exam/subjects/" + id.asText()).contextPath("/api"))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.code").value("HTTP-1"))
                .andExpect(jsonPath("$.data.projectName").value("科目HTTP测试"));

        // 修改：省略 description → 清空
        ObjectNode body = json.valueToTree(form);
        body.remove("description");
        body.put("name", "改名后的科目");
        mvc.perform(put("/api/exam/subjects/" + id.asText()).contextPath("/api")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(body)))
                .andExpect(jsonPath("$.code").value(200));

        mvc.perform(get("/api/exam/subjects/" + id.asText()).contextPath("/api"))
                .andExpect(jsonPath("$.data.name").value("改名后的科目"))
                .andExpect(jsonPath("$.data.description").isEmpty());

        // 删除
        mvc.perform(delete("/api/exam/subjects/" + id.asText()).contextPath("/api"))
                .andExpect(jsonPath("$.code").value(200));
        mvc.perform(get("/api/exam/subjects/" + id.asText()).contextPath("/api"))
                .andExpect(jsonPath("$.code").value(404));
    }

    @Test
    @DisplayName("重复编码返回 409，且只保留一条")
    void duplicateCodeReturns409() throws Exception {
        Long projectId = createProject();
        byte[] body = json.writeValueAsBytes(form(projectId, "科目", "DUP-HTTP"));

        mvc.perform(post("/api/exam/subjects").contextPath("/api")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(jsonPath("$.code").value(200));

        mvc.perform(post("/api/exam/subjects").contextPath("/api")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(jsonPath("$.code").value(409));

        mvc.perform(get("/api/exam/subjects").contextPath("/api")
                        .param("projectId", projectId.toString()))
                .andExpect(jsonPath("$.data.total").value(1));
    }

    @Test
    @DisplayName("参数校验：非法分页、非法路径ID、缺字段都返回业务码 400")
    void validationFailures() throws Exception {
        // 查询参数
        String[][] badQuery = {
                {"pageNum", "0"},
                {"pageSize", "101"},
                {"projectId", "-1"}
        };
        for (String[] param : badQuery) {
            mvc.perform(get("/api/exam/subjects").contextPath("/api").param(param[0], param[1]))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(400));
        }

        // 路径参数
        for (String id : new String[]{"0", "-5", "abc"}) {
            mvc.perform(get("/api/exam/subjects/" + id).contextPath("/api"))
                    .andExpect(jsonPath("$.code").value(400));
        }

        // 请求体缺必填
        mvc.perform(post("/api/exam/subjects").contextPath("/api")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(jsonPath("$.code").value(400));

        // 名称全空白
        ExamSubjectSaveDTO blank = form(createProject(), "   ", "BLANK");
        mvc.perform(post("/api/exam/subjects").contextPath("/api")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(blank)))
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    @DisplayName("不存在的项目返回 404")
    void missingProjectReturns404() throws Exception {
        ExamSubjectSaveDTO form = form(1L, "科目", "NO-PROJECT");
        mvc.perform(post("/api/exam/subjects").contextPath("/api")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(form)))
                .andExpect(jsonPath("$.code").value(404));
    }

    @Test
    @DisplayName("非法状态值返回 400（由 Service 用枚举校验）")
    void invalidStatusReturns400() throws Exception {
        ExamSubjectSaveDTO form = form(createProject(), "科目", "BAD-STATUS");
        form.setStatus("VIEWABLE");

        mvc.perform(post("/api/exam/subjects").contextPath("/api")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(form)))
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    @DisplayName("不存在的科目：详情/修改/删除都返回 404")
    void missingSubjectReturns404() throws Exception {
        mvc.perform(get("/api/exam/subjects/1").contextPath("/api"))
                .andExpect(jsonPath("$.code").value(404));

        ExamSubjectSaveDTO form = form(createProject(), "科目", "NA");
        mvc.perform(put("/api/exam/subjects/1").contextPath("/api")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(form)))
                .andExpect(jsonPath("$.code").value(404));

        mvc.perform(delete("/api/exam/subjects/1").contextPath("/api"))
                .andExpect(jsonPath("$.code").value(404));
    }

    private Long createProject() {
        ExamProjectSaveDTO form = new ExamProjectSaveDTO();
        form.setName("科目HTTP测试");
        form.setCode("SUBJ-" + UUID.randomUUID().toString().substring(0, 12));
        form.setSort(0);
        form.setStatus("ENABLED");
        return examProjectService.create(form);
    }

    private ExamSubjectSaveDTO form(Long projectId, String name, String code) {
        ExamSubjectSaveDTO form = new ExamSubjectSaveDTO();
        form.setProjectId(projectId);
        form.setName(name);
        form.setCode(code);
        form.setStatus("ENABLED");
        return form;
    }
}
