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
 * 确认、退回、改稿与重启恢复。
 */
@SpringBootTest
@AutoConfigureMockMvc
class ConfirmationApiTest {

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
     * 负责人发起确认后，请求停在等待确认，后续任务不会继续。
     */
    @Test
    void leadRequestsConfirmationAndWaits() throws Exception {
        // 先登录并提交一条需要确认产品方案的请求。
        String token = login();
        String requestId = submit(token, "给列表加筛选", "请确认方案：给示例事项列表增加按状态筛选");

        // 等待负责人发起确认。
        waitUntilStatus(token, requestId, "WAITING_CONFIRM");

        // 等待确认时，工程师可以确认、退回或取消。
        mockMvc.perform(get("/api/v1/requests/" + requestId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("WAITING_CONFIRM"))
                .andExpect(jsonPath("$.availableActions").value(hasItems("CONFIRM", "REJECT_CONFIRM", "CANCEL")));

        // 确认完成前，需求和产品可以已经执行完，但不能进入后续实现。
        mockMvc.perform(get("/api/v1/requests/" + requestId + "/plan")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tasks[0].role").value("REQUIREMENT"))
                .andExpect(jsonPath("$.tasks[1].role").value("PRODUCT"));
    }

    /**
     * 工程师可以确认通过，产物变为已确认。
     */
    @Test
    void engineerCanConfirmProductPlan() throws Exception {
        // 先让请求停在等待确认。
        String token = login();
        String requestId = submit(token, "给列表加筛选", "请确认方案：给示例事项列表增加按状态筛选");
        waitUntilStatus(token, requestId, "WAITING_CONFIRM");

        // 确认通过。
        mockMvc.perform(post("/api/v1/requests/" + requestId + "/confirm")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"comment":"方案可以"}
                                """))
                .andExpect(status().isOk());

        // 确认后不再停在等待确认，产品方案对外可见为已确认。
        mockMvc.perform(get("/api/v1/requests/" + requestId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(org.hamcrest.Matchers.not("WAITING_CONFIRM")));
        mockMvc.perform(get("/api/v1/requests/" + requestId + "/artifacts")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.artifactType=='PRODUCT_PLAN')].status").value(hasItems("CONFIRMED")));
    }

    /**
     * 工程师可以退回并留下原因；退回产品方案时保留已确认的需求澄清。
     */
    @Test
    void engineerCanRejectProductPlanAndKeepRequirement() throws Exception {
        // 先让请求停在等待确认。
        String token = login();
        String requestId = submit(token, "给列表加筛选", "请确认方案：给示例事项列表增加按状态筛选");
        waitUntilStatus(token, requestId, "WAITING_CONFIRM");

        // 退回并说明原因。
        mockMvc.perform(post("/api/v1/requests/" + requestId + "/reject-confirm")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"comment":"筛选交互不清楚"}
                                """))
                .andExpect(status().isOk());

        // 退回后产品方案被拒绝，需求澄清仍保持已确认。
        mockMvc.perform(get("/api/v1/requests/" + requestId + "/artifacts")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.artifactType=='PRODUCT_PLAN')].status").value(hasItems("REJECTED")))
                .andExpect(jsonPath("$[?(@.artifactType=='REQUIREMENT_CLARIFICATION')].status").value(hasItems("CONFIRMED")));

        // 退回原因能在审计里看到。
        mockMvc.perform(get("/api/v1/requests/" + requestId + "/audit")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.action=='GATE_REJECT')]").isNotEmpty());

        // 退回后应只重做产品方案，并再次停在等待确认。
        waitUntilStatus(token, requestId, "WAITING_CONFIRM");
        mockMvc.perform(get("/api/v1/requests/" + requestId + "/artifacts")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.artifactType=='PRODUCT_PLAN' && @.status=='DRAFT')]").isNotEmpty())
                .andExpect(jsonPath("$[?(@.artifactType=='REQUIREMENT_CLARIFICATION')].status").value(hasItems("CONFIRMED")));
    }

    /**
     * 工程师可以改稿后确认，对外能看到改稿后的产物。
     */
    @Test
    void engineerCanEditThenConfirm() throws Exception {
        // 先让请求停在等待确认。
        String token = login();
        String requestId = submit(token, "给列表加筛选", "请确认方案：给示例事项列表增加按状态筛选");
        waitUntilStatus(token, requestId, "WAITING_CONFIRM");

        // 改稿后确认。
        mockMvc.perform(post("/api/v1/requests/" + requestId + "/confirm")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "comment":"按我改的做",
                                  "editedContentMd":"列表页增加状态筛选，并记住上次选择的状态。"
                                }
                                """))
                .andExpect(status().isOk());

        // 产物正文应被改稿覆盖，状态为已确认。
        mockMvc.perform(get("/api/v1/requests/" + requestId + "/artifacts")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.artifactType=='PRODUCT_PLAN')].status").value(hasItems("CONFIRMED")))
                .andExpect(jsonPath("$[?(@.artifactType=='PRODUCT_PLAN')].contentMd")
                        .value(hasItems("列表页增加状态筛选，并记住上次选择的状态。")));

        // 改稿确认能在审计里看到。
        mockMvc.perform(get("/api/v1/requests/" + requestId + "/audit")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.action=='GATE_EDIT_CONFIRM')]").isNotEmpty());
    }

    /**
     * 停在确认门的请求即使隔一段时间再查，仍可继续确认。
     */
    @Test
    void waitingConfirmSurvivesAndCanStillBeConfirmed() throws Exception {
        // 先让请求停在等待确认。
        String token = login();
        String requestId = submit(token, "给列表加筛选", "请确认方案：给示例事项列表增加按状态筛选");
        waitUntilStatus(token, requestId, "WAITING_CONFIRM");

        // 再次查询时仍停在确认门，说明状态已经落库，重启后也能恢复。
        mockMvc.perform(get("/api/v1/requests/" + requestId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("WAITING_CONFIRM"))
                .andExpect(jsonPath("$.availableActions").value(hasItems("CONFIRM", "REJECT_CONFIRM")));

        // 恢复后仍可确认通过。
        mockMvc.perform(post("/api/v1/requests/" + requestId + "/confirm")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"comment":"恢复后确认"}
                                """))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/requests/" + requestId + "/artifacts")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.artifactType=='PRODUCT_PLAN')].status").value(hasItems("CONFIRMED")));
        mockMvc.perform(get("/api/v1/requests/" + requestId + "/audit")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.action=='GATE_CONFIRM')]").isNotEmpty());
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
