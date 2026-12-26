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
 * 负责人分派任务与补充提问。
 */
@SpringBootTest
@AutoConfigureMockMvc
class LeadTaskPlanApiTest {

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
     * 负责人可以只分派部分角色，工程师能查看当前计划和任务。
     */
    @Test
    void leadCreatesPartialTaskPlanVisibleToEngineer() throws Exception {
        // 先登录并提交一条只需后端的请求。
        String token = login();
        String requestId = submit(token, "只改一个后端接口", "只改示例事项列表的后端查询接口");

        // 等待负责人写出任务计划。
        waitUntilPlanReady(token, requestId);

        // 当前计划应是任务计划，并且只分派后端角色。
        mockMvc.perform(get("/api/v1/requests/" + requestId + "/plan")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("TASK_PLAN"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.tasks.length()").value(1))
                .andExpect(jsonPath("$.tasks[0].role").value("BACKEND"));
    }

    /**
     * 信息不足时，负责人向工程师追问，请求停在等待补充。
     */
    @Test
    void leadAsksEngineerAndWaitsForReply() throws Exception {
        // 先登录并提交一条信息不足的请求。
        String token = login();
        String requestId = submit(token, "给列表加筛选", "请补充信息：给示例事项列表增加筛选");

        // 等待负责人追问。
        JsonNode detail = waitUntilStatus(token, requestId, "WAITING_ENGINEER_REPLY");
        // 等待补充时，工程师可以回答或取消。
        org.junit.jupiter.api.Assertions.assertEquals("WAITING_ENGINEER_REPLY", detail.get("status").asText());
        mockMvc.perform(get("/api/v1/requests/" + requestId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("WAITING_ENGINEER_REPLY"))
                .andExpect(jsonPath("$.availableActions").value(hasItems("REPLY", "CANCEL")));
    }

    /**
     * 工程师提交补充回答后，负责人可以重新规划并写出任务。
     */
    @Test
    void engineerReplyLetsLeadReplan() throws Exception {
        // 先登录并提交一条信息不足的请求。
        String token = login();
        String requestId = submit(token, "给列表加筛选", "请补充信息：给示例事项列表增加筛选");
        waitUntilStatus(token, requestId, "WAITING_ENGINEER_REPLY");

        // 提交补充回答。
        mockMvc.perform(post("/api/v1/requests/" + requestId + "/reply")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"answer":"按状态筛选"}
                                """))
                .andExpect(status().isOk());

        // 重规划后应写出带任务的当前有效计划。
        waitUntilPlanVersion(token, requestId, 2);
        mockMvc.perform(get("/api/v1/requests/" + requestId + "/plan")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("TASK_PLAN"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.tasks.length()").value(2));
    }

    /**
     * 未分派的角色不会出现在当前任务里，请求也不会进入执行。
     */
    @Test
    void unassignedRolesAreNotStarted() throws Exception {
        // 先登录并提交一条只需后端的请求。
        String token = login();
        String requestId = submit(token, "只改一个后端接口", "只改示例事项列表的后端查询接口");
        waitUntilPlanReady(token, requestId);

        // 当前任务只有后端，没有需求、产品、前端或测试。
        MvcResult planResult = mockMvc.perform(get("/api/v1/requests/" + requestId + "/plan")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tasks.length()").value(1))
                .andExpect(jsonPath("$.tasks[0].role").value("BACKEND"))
                .andReturn();
        JsonNode tasks = objectMapper.readTree(planResult.getResponse().getContentAsString()).get("tasks");
        for (JsonNode task : tasks) {
            // 未分派角色不得出现在任务列表。
            org.junit.jupiter.api.Assertions.assertNotEquals("FRONTEND", task.get("role").asText());
            org.junit.jupiter.api.Assertions.assertNotEquals("TEST", task.get("role").asText());
            org.junit.jupiter.api.Assertions.assertNotEquals("PRODUCT", task.get("role").asText());
            org.junit.jupiter.api.Assertions.assertNotEquals("REQUIREMENT", task.get("role").asText());
        }

        // 只改后端时可以完成实现，但未分派角色仍然不会开工。
        waitUntilStatus(token, requestId, "COMPLETED");
        mockMvc.perform(get("/api/v1/requests/" + requestId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    /**
     * 重规划会留下新的有效计划，工程师看到的是最新一版。
     */
    @Test
    void replanKeepsPreviousPlanAndUsesLatestActive() throws Exception {
        // 先登录并提交一条信息不足的请求。
        String token = login();
        String requestId = submit(token, "给列表加筛选", "请补充信息：给示例事项列表增加筛选");
        waitUntilStatus(token, requestId, "WAITING_ENGINEER_REPLY");

        // 提交补充回答，触发重规划。
        mockMvc.perform(post("/api/v1/requests/" + requestId + "/reply")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"answer":"按状态筛选"}
                                """))
                .andExpect(status().isOk());

        // 当前计划必须是最新有效版本，并且已经带上任务。
        waitUntilPlanVersion(token, requestId, 2);
        mockMvc.perform(get("/api/v1/requests/" + requestId + "/plan")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.versionNo").value(2))
                .andExpect(jsonPath("$.tasks.length()").value(2));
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
     * @return 进入该状态后的详情 JSON
     */
    private JsonNode waitUntilStatus(String token, String requestId, String expected) throws Exception {
        JsonNode detail = null;
        // 异步规划最多等 10 秒。
        for (int i = 0; i < 50; i++) {
            MvcResult result = mockMvc.perform(get("/api/v1/requests/" + requestId)
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andReturn();
            detail = objectMapper.readTree(result.getResponse().getContentAsString());
            // 进入期望状态后停止轮询。
            if (expected.equals(detail.get("status").asText())) {
                return detail;
            }
            Thread.sleep(200);
        }
        throw new AssertionError("请求未在时限内进入 " + expected + "，最后状态="
                + (detail == null ? "null" : detail.get("status").asText()));
    }

    /**
     * 轮询计划接口，直到当前计划可查看或超时。
     *
     * @param token     登录令牌
     * @param requestId 研发请求 ID
     */
    private void waitUntilPlanReady(String token, String requestId) throws Exception {
        // 异步规划最多等 10 秒。
        for (int i = 0; i < 50; i++) {
            MvcResult result = mockMvc.perform(get("/api/v1/requests/" + requestId + "/plan")
                            .header("Authorization", "Bearer " + token))
                    .andReturn();
            // 计划已写出时停止轮询。
            if (result.getResponse().getStatus() == 200) {
                return;
            }
            Thread.sleep(200);
        }
        throw new AssertionError("负责人计划未在时限内写出");
    }

    /**
     * 轮询计划接口，直到当前计划达到指定版本或超时。
     *
     * @param token     登录令牌
     * @param requestId 研发请求 ID
     * @param versionNo 期望版本号
     */
    private void waitUntilPlanVersion(String token, String requestId, int versionNo) throws Exception {
        JsonNode plan = null;
        // 异步重规划最多等 10 秒。
        for (int i = 0; i < 50; i++) {
            MvcResult result = mockMvc.perform(get("/api/v1/requests/" + requestId + "/plan")
                            .header("Authorization", "Bearer " + token))
                    .andReturn();
            // 计划已写出时再核对版本。
            if (result.getResponse().getStatus() == 200) {
                plan = objectMapper.readTree(result.getResponse().getContentAsString());
                if (plan.get("versionNo").asInt() == versionNo) {
                    return;
                }
            }
            Thread.sleep(200);
        }
        throw new AssertionError("负责人计划未在时限内到达版本 " + versionNo + "，最后版本="
                + (plan == null ? "null" : plan.get("versionNo").asText()));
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
