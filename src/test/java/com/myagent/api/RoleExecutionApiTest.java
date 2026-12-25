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

import static org.hamcrest.Matchers.hasItems;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 按计划执行角色并交付产物。
 */
@SpringBootTest
@AutoConfigureMockMvc
class RoleExecutionApiTest {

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
     * 只有被分派的需求和产品角色会执行，并产出中文需求澄清和产品方案。
     */
    @Test
    void assignedRequirementAndProductRolesProduceChineseArtifacts() throws Exception {
        // 先登录并提交一条需要澄清和出方案的请求。
        String token = login();
        String requestId = submit(token, "给列表加筛选", "请澄清并给出方案：给示例事项列表增加按状态筛选");

        // 等待需求和产品角色写出产物。
        waitUntilArtifactsReady(token, requestId);

        // 当前计划只分派需求和产品，未分派后端。
        mockMvc.perform(get("/api/v1/requests/" + requestId + "/plan")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tasks.length()").value(2))
                .andExpect(jsonPath("$.tasks[0].role").value("REQUIREMENT"))
                .andExpect(jsonPath("$.tasks[1].role").value("PRODUCT"));

        // 产物列表里应有中文需求澄清和产品方案，且没有后端改动。
        MvcResult artifactsResult = mockMvc.perform(get("/api/v1/requests/" + requestId + "/artifacts")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].artifactType").value(hasItems("REQUIREMENT_CLARIFICATION", "PRODUCT_PLAN")))
                .andReturn();
        JsonNode artifacts = objectMapper.readTree(artifactsResult.getResponse().getContentAsString());
        boolean sawRequirement = false;
        boolean sawProduct = false;
        for (JsonNode artifact : artifacts) {
            String type = artifact.get("artifactType").asText();
            String content = artifact.get("contentMd").asText();
            // 未分派的后端角色不得产出改动说明。
            org.junit.jupiter.api.Assertions.assertNotEquals("BACKEND_CHANGE", type);
            if ("REQUIREMENT_CLARIFICATION".equals(type)) {
                sawRequirement = true;
                org.junit.jupiter.api.Assertions.assertTrue(content.matches("(?s).*[\\u4e00-\\u9fff].*"));
            }
            if ("PRODUCT_PLAN".equals(type)) {
                sawProduct = true;
                org.junit.jupiter.api.Assertions.assertTrue(content.matches("(?s).*[\\u4e00-\\u9fff].*"));
            }
        }
        org.junit.jupiter.api.Assertions.assertTrue(sawRequirement);
        org.junit.jupiter.api.Assertions.assertTrue(sawProduct);
    }

    /**
     * 工程师能订阅进度，看到状态变化、角色开始结束、产物生成和等待确认。
     */
    @Test
    void engineerCanSubscribeProgressEvents() throws Exception {
        // 先登录并提交一条会进入确认门的请求。
        String token = login();
        String requestId = submit(token, "给列表加筛选", "请确认方案：给示例事项列表增加按状态筛选");
        waitUntilStatus(token, requestId, "WAITING_CONFIRM");

        // 订阅进度事件，应能看到关键进度。
        MvcResult eventsResult = mockMvc.perform(get("/api/v1/requests/" + requestId + "/events")
                        .header("Authorization", "Bearer " + token)
                        .accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(status().isOk())
                .andReturn();
        String body = eventsResult.getResponse().getContentAsString();
        org.junit.jupiter.api.Assertions.assertTrue(body.contains("STATUS_CHANGED"));
        org.junit.jupiter.api.Assertions.assertTrue(body.contains("ROLE_STARTED"));
        org.junit.jupiter.api.Assertions.assertTrue(body.contains("ROLE_FINISHED"));
        org.junit.jupiter.api.Assertions.assertTrue(body.contains("ARTIFACT_CREATED"));
        org.junit.jupiter.api.Assertions.assertTrue(body.contains("WAITING_CONFIRM"));
    }

    /**
     * 未确认的产品方案草稿不会进入正式记忆。
     */
    @Test
    void unconfirmedDraftDoesNotEnterMemory() throws Exception {
        // 先让请求停在等待确认，此时产品方案仍是草稿。
        String token = login();
        String requestId = submit(token, "给列表加筛选", "请确认方案：给示例事项列表增加按状态筛选");
        waitUntilStatus(token, requestId, "WAITING_CONFIRM");

        // 正式记忆里不应出现这条请求的草稿内容。
        mockMvc.perform(get("/api/v1/memories")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.requestId=='" + requestId + "')]").isEmpty());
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
     * 轮询详情，直到请求进入指定状态或超时。
     *
     * @param token     登录令牌
     * @param requestId 研发请求 ID
     * @param expected  期望状态
     */
    private void waitUntilStatus(String token, String requestId, String expected) throws Exception {
        JsonNode detail = null;
        // 异步执行最多等 10 秒。
        for (int i = 0; i < 50; i++) {
            MvcResult result = mockMvc.perform(get("/api/v1/requests/" + requestId)
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andReturn();
            detail = objectMapper.readTree(result.getResponse().getContentAsString());
            // 进入期望状态后停止轮询。
            if (expected.equals(detail.get("status").asText())) {
                return;
            }
            Thread.sleep(200);
        }
        throw new AssertionError("请求未在时限内进入 " + expected + "，最后状态="
                + (detail == null ? "null" : detail.get("status").asText()));
    }

    /**
     * 轮询产物列表，直到需求澄清和产品方案都已写出或超时。
     *
     * @param token     登录令牌
     * @param requestId 研发请求 ID
     */
    private void waitUntilArtifactsReady(String token, String requestId) throws Exception {
        // 异步执行最多等 10 秒。
        for (int i = 0; i < 50; i++) {
            MvcResult result = mockMvc.perform(get("/api/v1/requests/" + requestId + "/artifacts")
                            .header("Authorization", "Bearer " + token))
                    .andReturn();
            if (result.getResponse().getStatus() == 200) {
                JsonNode artifacts = objectMapper.readTree(result.getResponse().getContentAsString());
                boolean sawRequirement = false;
                boolean sawProduct = false;
                for (JsonNode artifact : artifacts) {
                    String type = artifact.get("artifactType").asText();
                    if ("REQUIREMENT_CLARIFICATION".equals(type)) {
                        sawRequirement = true;
                    }
                    if ("PRODUCT_PLAN".equals(type)) {
                        sawProduct = true;
                    }
                }
                if (sawRequirement && sawProduct) {
                    return;
                }
            }
            Thread.sleep(200);
        }
        throw new AssertionError("需求澄清和产品方案未在时限内写出");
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
