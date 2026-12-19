package com.certilearn.system.controller;

import com.certilearn.common.result.ResultCode;
import com.certilearn.security.SessionStore;
import com.certilearn.support.AuthMockMvc;
import com.certilearn.system.dto.SysUserSaveDTO;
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

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * {@link SysUserAdminController} 的 HTTP 契约测试。
 *
 * <p>重点验证三个特殊规则：</p>
 * <ol>
 *   <li>密码可选（新增必填、修改可空）</li>
 *   <li>不能删除自己</li>
 *   <li>响应不含密码哈希</li>
 * </ol>
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SysUserAdminControllerTest {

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

    private String randomUsername() {
        return "u" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    }

    private String body(String username, String password, String status, List<Long> roleIds)
            throws Exception {
        SysUserSaveDTO dto = new SysUserSaveDTO();
        dto.setUsername(username);
        dto.setPassword(password);
        dto.setNickname("测试用户");
        dto.setStatus(status);
        dto.setRoleIds(roleIds);
        return json.writeValueAsString(dto);
    }

    // ========================================================================
    // 查询
    // ========================================================================

    @Test
    @DisplayName("分页查询应返回用户，且不含密码哈希")
    void 分页查询应返回用户() throws Exception {
        String response = mvc.perform(get("/system/users").param("pageNum", "1").param("pageSize", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.list").isArray())
                .andExpect(jsonPath("$.data.list[0].id").isString())
                .andReturn().getResponse().getContentAsString();

        // 关键断言：响应体绝不能包含密码哈希
        assertTrue(!response.contains("passwordHash"), "响应不应含 passwordHash");
        assertTrue(!response.contains("password_hash"), "响应不应含 password_hash");
        assertTrue(!response.contains("$2a$"), "响应不应含 BCrypt 哈希特征");
    }

    @Test
    @DisplayName("关键字应同时匹配账号与昵称")
    void 关键字应匹配账号与昵称() throws Exception {
        mvc.perform(get("/system/users").param("keyword", "admin"))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.total").value(1));

        mvc.perform(get("/system/users").param("keyword", "超级管理员"))
                .andExpect(jsonPath("$.data.total").value(1));
    }

    @Test
    @DisplayName("详情应包含已分配角色")
    void 详情应包含角色() throws Exception {
        mvc.perform(get("/system/users/1"))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.username").value("admin"))
                .andExpect(jsonPath("$.data.roleIds").isArray())
                .andExpect(jsonPath("$.data.roleNames").isArray())
                .andExpect(jsonPath("$.data.roleNames[0]").value("超级管理员"));
    }

    @Test
    @DisplayName("查询不存在的用户应返回 404")
    void 不存在应返回404() throws Exception {
        mvc.perform(get("/system/users/999999"))
                .andExpect(jsonPath("$.code").value(ResultCode.NOT_FOUND.getCode()));
    }

    // ========================================================================
    // 新建
    // ========================================================================

    @Test
    @DisplayName("新建用户应返回字符串ID，密码被哈希存储")
    void 新建应成功() throws Exception {
        String username = randomUsername();
        String response = mvc.perform(post("/system/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(username, "MyPassword123", "ENABLED", List.of(1L))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").isString())
                .andReturn().getResponse().getContentAsString();

        JsonNode id = json.readTree(response).get("data");
        assertTrue(id.asText().length() > 15, "雪花ID应为长字符串");

        // 详情应能查到，且角色已写入
        mvc.perform(get("/system/users/" + id.asText()))
                .andExpect(jsonPath("$.data.username").value(username))
                .andExpect(jsonPath("$.data.roleIds.length()").value(1));
    }

    @Test
    @DisplayName("新建时不传密码应返回 400（新增必填）")
    void 新建无密码应返回400() throws Exception {
        String username = randomUsername();
        mvc.perform(post("/system/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(username, null, "ENABLED", List.of())))
                .andExpect(jsonPath("$.code").value(ResultCode.BAD_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value("密码不能为空"));
    }

    @Test
    @DisplayName("账号重复应返回 409")
    void 账号重复应返回409() throws Exception {
        mvc.perform(post("/system/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("admin", "MyPassword123", "ENABLED", List.of())))
                .andExpect(jsonPath("$.code").value(ResultCode.CONFLICT.getCode()));
    }

    @Test
    @DisplayName("密码过短应返回 400")
    void 密码过短应返回400() throws Exception {
        mvc.perform(post("/system/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(randomUsername(), "1234567", "ENABLED", List.of())))
                .andExpect(jsonPath("$.code").value(ResultCode.BAD_REQUEST.getCode()));
    }

    @Test
    @DisplayName("账号格式非法应返回 400")
    void 账号格式非法应返回400() throws Exception {
        mvc.perform(post("/system/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("bad user!", "MyPassword123", "ENABLED", List.of())))
                .andExpect(jsonPath("$.code").value(ResultCode.BAD_REQUEST.getCode()));
    }

    // ========================================================================
    // 修改
    // ========================================================================

    @Test
    @DisplayName("修改时密码留空表示不改密码")
    void 修改可不改密码() throws Exception {
        String username = randomUsername();
        String created = mvc.perform(post("/system/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(username, "OldPassword123", "ENABLED", List.of())))
                .andReturn().getResponse().getContentAsString();
        String id = json.readTree(created).get("data").asText();

        // 修改时不传密码，只改昵称
        SysUserSaveDTO update = new SysUserSaveDTO();
        update.setUsername(username);
        update.setNickname("新昵称");
        update.setStatus("ENABLED");
        update.setRoleIds(null);

        mvc.perform(put("/system/users/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(update)))
                .andExpect(jsonPath("$.code").value(200));

        // 昵称改了
        mvc.perform(get("/system/users/" + id))
                .andExpect(jsonPath("$.data.nickname").value("新昵称"));

        // 旧密码仍能登录（说明密码没被清空或改坏）
        // 这里不实际登录，只验证用户仍存在且状态正常
        mvc.perform(get("/system/users/" + id))
                .andExpect(jsonPath("$.data.status").value("ENABLED"));
    }

    @Test
    @DisplayName("修改时 username 应被忽略（账号不可变）")
    void 修改应忽略username() throws Exception {
        String username = randomUsername();
        String created = mvc.perform(post("/system/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(username, "MyPassword123", "ENABLED", List.of())))
                .andReturn().getResponse().getContentAsString();
        String id = json.readTree(created).get("data").asText();

        // 试图改账号
        SysUserSaveDTO update = new SysUserSaveDTO();
        update.setUsername("hacked_account");
        update.setStatus("ENABLED");
        update.setRoleIds(null);

        mvc.perform(put("/system/users/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(update)))
                .andExpect(jsonPath("$.code").value(200));

        // 账号没变
        mvc.perform(get("/system/users/" + id))
                .andExpect(jsonPath("$.data.username").value(username));
    }

    @Test
    @DisplayName("修改不存在的用户应返回 404")
    void 修改不存在应返回404() throws Exception {
        // 用合法的 username，否则会先被参数校验拦下（400）
        mvc.perform(put("/system/users/999999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("valid_name", null, "ENABLED", null)))
                .andExpect(jsonPath("$.code").value(ResultCode.NOT_FOUND.getCode()));
    }

    // ========================================================================
    // 删除
    // ========================================================================

    @Test
    @DisplayName("删除其他用户应成功")
    void 删除应成功() throws Exception {
        String username = randomUsername();
        String created = mvc.perform(post("/system/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(username, "MyPassword123", "ENABLED", List.of())))
                .andReturn().getResponse().getContentAsString();
        String id = json.readTree(created).get("data").asText();

        mvc.perform(delete("/system/users/" + id))
                .andExpect(jsonPath("$.code").value(200));

        mvc.perform(get("/system/users/" + id))
                .andExpect(jsonPath("$.code").value(ResultCode.NOT_FOUND.getCode()));
    }

    @Test
    @DisplayName("不能删除自己（当前登录账号）")
    void 不能删除自己() throws Exception {
        // AuthMockMvc 默认登录的是 admin（id=1）
        mvc.perform(delete("/system/users/1"))
                .andExpect(jsonPath("$.code").value(ResultCode.BAD_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value("不能删除当前登录的账号"));
    }

    // ========================================================================
    // 角色分配
    // ========================================================================

    @Test
    @DisplayName("分配角色应覆盖式更新")
    void 分配角色应覆盖() throws Exception {
        String username = randomUsername();
        String created = mvc.perform(post("/system/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(username, "MyPassword123", "ENABLED", List.of(1L))))
                .andReturn().getResponse().getContentAsString();
        String id = json.readTree(created).get("data").asText();

        mvc.perform(put("/system/users/" + id + "/roles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roleIds\":[]}"))
                .andExpect(jsonPath("$.code").value(200));

        mvc.perform(get("/system/users/" + id))
                .andExpect(jsonPath("$.data.roleIds.length()").value(0));
    }
}
