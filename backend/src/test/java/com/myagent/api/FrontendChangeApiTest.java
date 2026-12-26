package com.myagent.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.myagent.ProjectPaths;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 前端角色只在请求工作区改示例页面。
 */
@SpringBootTest
@AutoConfigureMockMvc
class FrontendChangeApiTest {

    /** 种子数据中的示例仓库 ID。 */
    private static final String SAMPLE_REPOSITORY_ID = "22222222-2222-2222-2222-222222222222";

    /** 模拟 HTTP 调用，不启动真实端口。 */
    @Autowired
    private MockMvc mockMvc;

    /** 解析响应 JSON。 */
    @Autowired
    private ObjectMapper objectMapper;

    /**
     * 每个用例前后都取消未结束请求，避免占用导致 409。
     */
    @BeforeEach
    @AfterEach
    void cancelUnfinishedRequests() throws Exception {
        // 先登录，清理动作也走真实接口。
        String token = login();
        // 列出当前工程师的请求。
        MvcResult result = mockMvc.perform(get("/api/v1/requests")
                        .header("Authorization", "Bearer " + token))
                .andReturn();
        // 列表失败时不继续清理。
        if (result.getResponse().getStatus() != 200) {
            return;
        }
        // 解析请求列表。
        JsonNode requests = objectMapper.readTree(result.getResponse().getContentAsString());
        for (JsonNode request : requests) {
            // 取出每条请求的状态。
            String current = request.get("status").asText();
            // 未进入终态的请求都取消掉，释放全局锁。
            if (!current.equals("COMPLETED") && !current.equals("REJECTED")
                    && !current.equals("FAILED") && !current.equals("CANCELLED")) {
                mockMvc.perform(post("/api/v1/requests/" + request.get("id").asText() + "/cancel")
                        .header("Authorization", "Bearer " + token));
            }
        }
    }

    /**
     * 只改前端时，页面改动只发生在请求工作区。
     */
    @Test
    void frontendChangeWritesOnlyInRequestWorktree() throws Exception {
        // 先登录并提交一条只改前端的请求。
        String token = login();
        String requestId = submit(token, "只改列表页", "只改示例事项列表的前端页面");
        waitUntilWorkBranch(token, requestId);

        // 等待前端角色在工作区改出页面。
        java.nio.file.Path worktreeFile = ProjectPaths.resolve(".worktrees").resolve(requestId).resolve("web/index.html");
        String original = java.nio.file.Files.readString(ProjectPaths.resolve("samples/item-list/web/index.html"));
        String worktreeContent = waitUntilFileChanged(worktreeFile, original);
        org.junit.jupiter.api.Assertions.assertNotEquals(original, worktreeContent);

        // 主工作区页面保持不动。
        String mainContent = java.nio.file.Files.readString(ProjectPaths.resolve("samples/item-list/web/index.html"));
        org.junit.jupiter.api.Assertions.assertEquals(original, mainContent);
    }

    /**
     * 提交一条研发请求，返回请求 ID。
     *
     * @param token      登录令牌
     * @param title      标题
     * @param rawRequest 原文
     * @return 新建请求 ID
     */
    private String submit(String token, String title, String rawRequest) throws Exception {
        // 调用提交接口并确认创建成功。
        MvcResult result = mockMvc.perform(post("/api/v1/requests")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "repositoryId":"%s",
                                  "title":"%s",
                                  "rawRequest":"%s"
                                }
                                """.formatted(SAMPLE_REPOSITORY_ID, title, rawRequest)))
                .andExpect(status().isCreated())
                .andReturn();
        // 从响应中取出请求 ID。
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText();
    }

    /**
     * 轮询详情，直到写出工作分支或超时。
     *
     * @param token     登录令牌
     * @param requestId 研发请求 ID
     */
    private void waitUntilWorkBranch(String token, String requestId) throws Exception {
        JsonNode detail = null;
        // 异步执行最多等 15 秒。
        for (int i = 0; i < 75; i++) {
            MvcResult result = mockMvc.perform(get("/api/v1/requests/" + requestId)
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andReturn();
            detail = objectMapper.readTree(result.getResponse().getContentAsString());
            JsonNode workBranch = detail.get("workBranch");
            // 工作分支已写出时停止轮询。
            if (workBranch != null && !workBranch.isNull() && !workBranch.asText().isBlank()) {
                return;
            }
            Thread.sleep(200);
        }
        throw new AssertionError("工作分支未在时限内创建，最后状态="
                + (detail == null ? "null" : detail.get("status").asText()));
    }

    /**
     * 轮询工作区文件，直到内容相对原文发生变化或超时。
     *
     * @param file     工作区文件
     * @param original 改动前内容
     * @return 改动后内容
     */
    private String waitUntilFileChanged(java.nio.file.Path file, String original) throws Exception {
        // 异步改页面最多等 15 秒。
        for (int i = 0; i < 75; i++) {
            if (java.nio.file.Files.isRegularFile(file)) {
                String current = java.nio.file.Files.readString(file);
                // 工作区文件已改动时停止轮询。
                if (!original.equals(current)) {
                    return current;
                }
            }
            Thread.sleep(200);
        }
        throw new AssertionError("工作区页面未在时限内改动：" + file);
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
