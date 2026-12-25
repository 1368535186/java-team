package com.myagent.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 登录、退出和受保护接口的鉴权测试。
 */
@SpringBootTest
@AutoConfigureMockMvc
class AuthApiTest {

    /** 模拟 HTTP 调用，不启动真实端口。 */
    @Autowired
    private MockMvc mockMvc;

    /** 解析登录响应里的令牌。 */
    @Autowired
    private ObjectMapper objectMapper;

    /**
     * 演示账号用正确密码登录后，应拿到令牌和展示名。
     */
    @Test
    void demoEngineerCanLoginAndReceiveSession() throws Exception {
        // 使用种子数据里的 demo / demo123。
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"demo","password":"demo123"}
                                """))
                .andExpect(status().isOk())
                // 成功响应必须带令牌和展示名。
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.displayName").value("演示工程师"));
    }

    /**
     * 密码错误时返回 401。
     */
    @Test
    void wrongPasswordIsRejected() throws Exception {
        // 账号存在但密码错误，不能登录。
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"demo","password":"wrong"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    /**
     * 未登录访问受保护接口时返回 401。
     */
    @Test
    void anonymousCannotAccessProtectedApi() throws Exception {
        // 仓库列表需要登录。
        mockMvc.perform(get("/api/v1/repositories"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("未登录或会话已失效"));
    }

    /**
     * 登录后可以列出可协作仓库。
     */
    @Test
    void loggedInEngineerCanListRepositories() throws Exception {
        // 先登录拿到令牌。
        String token = login();

        // 带上 Bearer 令牌访问仓库列表。
        mockMvc.perform(get("/api/v1/repositories")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                // 种子数据里应有示例仓库。
                .andExpect(jsonPath("$[0].name").value("示例事项列表"))
                .andExpect(jsonPath("$[0].sourceType").value("SAMPLE"));
    }

    /**
     * 退出后原令牌立即失效。
     */
    @Test
    void logoutInvalidatesSession() throws Exception {
        // 先登录拿到令牌。
        String token = login();

        // 退出当前会话。
        mockMvc.perform(post("/api/v1/auth/logout")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        // 再用原令牌访问受保护接口，应返回未登录。
        mockMvc.perform(get("/api/v1/repositories")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    /**
     * 用演示账号登录，返回令牌。
     *
     * @return Sa-Token 令牌
     */
    private String login() throws Exception {
        // 调用登录接口并确认成功。
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"demo","password":"demo123"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        // 从响应 JSON 中取出 token。
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        return body.get("token").asText();
    }
}
