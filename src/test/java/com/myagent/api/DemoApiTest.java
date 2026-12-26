package com.myagent.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 示例仓库演示：登录后提交筛选需求，最终能看到变更说明、diff 和测试情况。
 */
@SpringBootTest
@AutoConfigureMockMvc
class DemoApiTest {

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
     * 演示账号能登录，并看到示例仓库。
     */
    @Test
    void demoEngineerCanLoginAndSeeSampleRepository() throws Exception {
        // 演示账号登录后应拿到令牌。
        String token = login();
        // 仓库列表里应有示例事项列表。
        mockMvc.perform(get("/api/v1/repositories")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("示例事项列表"));
    }

    /**
     * 提交筛选条件演示请求后，能看到变更说明、diff 和测试情况。
     */
    @Test
    void demoFilterRequestCompletesWithSummaryDiffAndTestResult() throws Exception {
        // 先登录并提交演示需求。
        String token = login();
        String requestId = submit(token, "给事项列表增加筛选", "给示例事项列表增加按状态筛选");

        // 等待协作完成。
        JsonNode detail = waitUntilStatus(token, requestId, "COMPLETED");
        org.junit.jupiter.api.Assertions.assertEquals("COMPLETED", detail.get("status").asText());
        // 详情里应能看到测试通过。
        org.junit.jupiter.api.Assertions.assertEquals("PASSED", detail.get("testStatus").asText());

        // 工程师能看到当前 diff。
        mockMvc.perform(get("/api/v1/requests/" + requestId + "/diff")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.diff").value(org.hamcrest.Matchers.containsString("按状态筛选事项")));

        // 产物里应有中文变更说明和测试报告。
        MvcResult artifacts = mockMvc.perform(get("/api/v1/requests/" + requestId + "/artifacts")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode list = objectMapper.readTree(artifacts.getResponse().getContentAsString());
        boolean sawSummary = false;
        boolean sawTestReport = false;
        for (JsonNode artifact : list) {
            String type = artifact.get("artifactType").asText();
            if ("CHANGE_SUMMARY".equals(type)) {
                sawSummary = true;
            }
            if ("TEST_REPORT".equals(type)) {
                sawTestReport = true;
            }
        }
        org.junit.jupiter.api.Assertions.assertTrue(sawSummary);
        org.junit.jupiter.api.Assertions.assertTrue(sawTestReport);
    }

    /**
     * 示例仓库的事项数据不进入应用库，处理台也不提供事项接口。
     */
    @Test
    void sampleItemDataDoesNotEnterApplicationApi() throws Exception {
        // 先登录。
        String token = login();
        // 应用 API 不应暴露示例仓库的事项接口。
        mockMvc.perform(get("/api/v1/items")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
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
     * 轮询详情，直到进入指定状态或超时。
     *
     * @param token     登录令牌
     * @param requestId 研发请求 ID
     * @param expected  期望状态
     * @return 详情 JSON
     */
    private JsonNode waitUntilStatus(String token, String requestId, String expected) throws Exception {
        JsonNode detail = null;
        // 异步执行最多等 15 秒。
        for (int i = 0; i < 75; i++) {
            MvcResult result = mockMvc.perform(get("/api/v1/requests/" + requestId)
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andReturn();
            detail = objectMapper.readTree(result.getResponse().getContentAsString());
            // 进入期望状态时停止轮询。
            if (expected.equals(detail.get("status").asText())) {
                return detail;
            }
            Thread.sleep(200);
        }
        throw new AssertionError("请求未在时限内进入 " + expected + "，最后状态="
                + (detail == null ? "null" : detail.get("status").asText()));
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
