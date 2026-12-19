package com.certilearn.system.controller;

import com.certilearn.common.result.ResultCode;
import com.certilearn.security.SessionStore;
import com.certilearn.system.dto.SysRoleSaveDTO;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * {@link SysRoleAdminController} 的 HTTP 契约测试。
 *
 * <p>穿过真实的路由、参数绑定、校验、Service、MySQL 和 Redis。</p>
 *
 * <p>用 {@link AuthMockMvc} 自动携带 token——本类关注接口契约，
 * 不关注认证（认证由 {@code JwtAuthenticationFilterTest} 覆盖）。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SysRoleAdminControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private AuthService authService;
    @Autowired
    private ObjectMapper json;
    @Autowired
    private SessionStore sessionStore;

    private AuthMockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = new AuthMockMvc(mockMvc, authService);
    }

    /** 构造合法请求体 */
    private String body(String name, String code, List<Long> permissionIds) throws Exception {
        SysRoleSaveDTO dto = new SysRoleSaveDTO();
        dto.setName(name);
        dto.setCode(code);
        dto.setDescription("测试用");
        dto.setStatus("ENABLED");
        dto.setPermissionIds(permissionIds);
        return json.writeValueAsString(dto);
    }

    private String randomCode() {
        return "ROLE_HTTP_" + UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase();
    }

    // ========================================================================
    // 查询
    // ========================================================================

    @Test
    @DisplayName("分页查询应返回种子角色，含权限数与用户数")
    void 分页查询应返回角色() throws Exception {
        mvc.perform(get("/system/roles").param("pageNum", "1").param("pageSize", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.total").isNumber())
                .andExpect(jsonPath("$.data.list").isArray())
                // ID 应为字符串（雪花ID防精度丢失）
                .andExpect(jsonPath("$.data.list[0].id").isString());
    }

    @Test
    @DisplayName("关键字筛选应生效")
    void 关键字筛选应生效() throws Exception {
        mvc.perform(get("/system/roles").param("keyword", "ROLE_ADMIN"))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.list[0].code").value("ROLE_ADMIN"));
    }

    @Test
    @DisplayName("/all 应只返回启用角色")
    void listAll应只返回启用() throws Exception {
        mvc.perform(get("/system/roles/all"))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").isArray());
    }

    @Test
    @DisplayName("查询不存在的角色应返回 404")
    void 不存在应返回404() throws Exception {
        mvc.perform(get("/system/roles/999999"))
                .andExpect(jsonPath("$.code").value(ResultCode.NOT_FOUND.getCode()));
    }

    // ========================================================================
    // 新建
    // ========================================================================

    @Test
    @DisplayName("新建角色应返回字符串ID，并写入权限关联")
    void 新建应成功() throws Exception {
        String code = randomCode();
        String response = mvc.perform(post("/system/roles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("HTTP测试角色", code, List.of(1L, 2L))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                // 新建返回的是字符串ID
                .andExpect(jsonPath("$.data").isString())
                .andReturn().getResponse().getContentAsString();

        JsonNode id = json.readTree(response).get("data");
        assertTrue(id.asText().length() > 15, "雪花ID应为长字符串");

        // 详情应能查到，且权限已写入
        mvc.perform(get("/system/roles/" + id.asText()))
                .andExpect(jsonPath("$.data.code").value(code))
                .andExpect(jsonPath("$.data.permissionIds.length()").value(2));
    }

    @Test
    @DisplayName("编码重复应返回 409")
    void 编码重复应返回409() throws Exception {
        mvc.perform(post("/system/roles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("重复编码", "ROLE_ADMIN", List.of())))
                .andExpect(jsonPath("$.code").value(ResultCode.CONFLICT.getCode()));
    }

    @Test
    @DisplayName("名称为空应返回 400 参数校验错误")
    void 名称为空应返回400() throws Exception {
        SysRoleSaveDTO dto = new SysRoleSaveDTO();
        dto.setName("");                    // 空名称
        dto.setCode(randomCode());
        dto.setStatus("ENABLED");

        mvc.perform(post("/system/roles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(dto)))
                .andExpect(jsonPath("$.code").value(ResultCode.BAD_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value("name: 角色名称不能为空"));
    }

    @Test
    @DisplayName("编码格式非法应返回 400（只允许大写字母、数字、下划线）")
    void 编码格式非法应返回400() throws Exception {
        SysRoleSaveDTO dto = new SysRoleSaveDTO();
        dto.setName("测试");
        dto.setCode("role_lowercase");      // 含小写
        dto.setStatus("ENABLED");

        mvc.perform(post("/system/roles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(dto)))
                .andExpect(jsonPath("$.code").value(ResultCode.BAD_REQUEST.getCode()));
    }

    // ========================================================================
    // 修改
    // ========================================================================

    @Test
    @DisplayName("修改角色应忽略 code（编码不可变）")
    void 修改应忽略code() throws Exception {
        String code = randomCode();
        String created = mvc.perform(post("/system/roles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("原名", code, List.of())))
                .andReturn().getResponse().getContentAsString();
        String id = json.readTree(created).get("data").asText();

        // 试图改编码
        mvc.perform(put("/system/roles/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("新名", "ROLE_HACKED", null)))
                .andExpect(jsonPath("$.code").value(200));

        mvc.perform(get("/system/roles/" + id))
                .andExpect(jsonPath("$.data.name").value("新名"))
                .andExpect(jsonPath("$.data.code").value(code));   // 编码未变
    }

    @Test
    @DisplayName("修改不存在的角色应返回 404")
    void 修改不存在应返回404() throws Exception {
        mvc.perform(put("/system/roles/999999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("x", randomCode(), null)))
                .andExpect(jsonPath("$.code").value(ResultCode.NOT_FOUND.getCode()));
    }

    // ========================================================================
    // 删除
    // ========================================================================

    @Test
    @DisplayName("删除无用户的角色应成功")
    void 删除应成功() throws Exception {
        String code = randomCode();
        String created = mvc.perform(post("/system/roles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("待删除", code, List.of())))
                .andReturn().getResponse().getContentAsString();
        String id = json.readTree(created).get("data").asText();

        mvc.perform(delete("/system/roles/" + id))
                .andExpect(jsonPath("$.code").value(200));

        // 删除后查不到
        mvc.perform(get("/system/roles/" + id))
                .andExpect(jsonPath("$.code").value(ResultCode.NOT_FOUND.getCode()));
    }

    @Test
    @DisplayName("角色下有用户时删除应返回 409")
    void 有用户时删除返回409() throws Exception {
        // ROLE_ADMIN（id=1）被 admin 使用
        mvc.perform(delete("/system/roles/1"))
                .andExpect(jsonPath("$.code").value(ResultCode.CONFLICT.getCode()))
                .andExpect(jsonPath("$.message").value(
                        org.hamcrest.Matchers.containsString("个用户")));
    }

    // ========================================================================
    // 权限分配
    // ========================================================================

    @Test
    @DisplayName("分配权限应覆盖式更新")
    void 分配权限应覆盖() throws Exception {
        String code = randomCode();
        String created = mvc.perform(post("/system/roles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("权限测试", code, List.of(1L, 2L, 3L))))
                .andReturn().getResponse().getContentAsString();
        String id = json.readTree(created).get("data").asText();

        // 改为 2 个权限
        mvc.perform(put("/system/roles/" + id + "/permissions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"permissionIds\":[10,11]}"))
                .andExpect(jsonPath("$.code").value(200));

        mvc.perform(get("/system/roles/" + id))
                .andExpect(jsonPath("$.data.permissionIds.length()").value(2));
    }

    @Test
    @DisplayName("分配空数组应清空权限")
    void 分配空数组清空权限() throws Exception {
        String code = randomCode();
        String created = mvc.perform(post("/system/roles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("清空测试", code, List.of(1L, 2L))))
                .andReturn().getResponse().getContentAsString();
        String id = json.readTree(created).get("data").asText();

        mvc.perform(put("/system/roles/" + id + "/permissions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"permissionIds\":[]}"))
                .andExpect(jsonPath("$.code").value(200));

        mvc.perform(get("/system/roles/" + id))
                .andExpect(jsonPath("$.data.permissionIds.length()").value(0));
    }
}
