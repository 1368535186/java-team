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
 * 研发请求提交、列表、详情、取消，以及“同一时间只允许一条未结束请求”的测试。
 */
@SpringBootTest
@AutoConfigureMockMvc
class RequestApiTest {

    /** 种子数据中的示例仓库 ID。 */
    private static final String SAMPLE_REPOSITORY_ID = "22222222-2222-2222-2222-222222222222";

    /** 模拟 HTTP 调用，不启动真实端口。 */
    @Autowired
    private MockMvc mockMvc;

    /** 解析响应 JSON。 */
    @Autowired
    private ObjectMapper objectMapper;

    /**
     * 每个用例前后都取消未结束请求，避免上一次留下的占用导致 409。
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
        // 列表失败时不继续清理，避免把环境问题掩盖成取消失败。
        if (result.getResponse().getStatus() != 200) {
            return;
        }
        // 解析请求列表。
        JsonNode requests = objectMapper.readTree(result.getResponse().getContentAsString());
        for (JsonNode request : requests) {
            // 取出每条请求的状态。
            String status = request.get("status").asText();
            // 未进入终态的请求都取消掉，释放全局锁。
            if (!status.equals("COMPLETED") && !status.equals("REJECTED")
                    && !status.equals("FAILED") && !status.equals("CANCELLED")) {
                mockMvc.perform(post("/api/v1/requests/" + request.get("id").asText() + "/cancel")
                        .header("Authorization", "Bearer " + token));
            }
        }
    }

    /**
     * 工程师可以提交研发请求，并在列表里看到它。
     */
    @Test
    void engineerCanSubmitRequestAndSeeItInList() throws Exception {
        // 先登录。
        String token = login();

        // 提交一条挂到示例仓库的研发请求。
        mockMvc.perform(post("/api/v1/requests")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "repositoryId":"%s",
                                  "title":"给事项列表增加筛选",
                                  "rawRequest":"给示例事项列表增加按状态筛选"
                                }
                                """.formatted(SAMPLE_REPOSITORY_ID)))
                .andExpect(status().isCreated())
                // 新建请求应有 ID，状态为 SUBMITTED。
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.title").value("给事项列表增加筛选"))
                .andExpect(jsonPath("$.status").value("SUBMITTED"));

        // 提交后会进入负责人规划。
        String requestId = objectMapper.readTree(
                mockMvc.perform(get("/api/v1/requests")
                                .header("Authorization", "Bearer " + token))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$[0].title").value("给事项列表增加筛选"))
                        .andReturn()
                        .getResponse()
                        .getContentAsString()
        ).get(0).get("id").asText();
        waitUntilPlanning(token, requestId);
    }

    /**
     * 详情应返回当前状态，以及未结束请求可执行的取消动作。
     */
    @Test
    void requestDetailShowsStatusAndAvailableActions() throws Exception {
        // 先登录并提交一条请求。
        String token = login();
        String requestId = submit(token);

        // 查询详情。改代码请求完成后不再开放取消。
        waitUntilCompleted(token, requestId);
        mockMvc.perform(get("/api/v1/requests/" + requestId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(requestId))
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.availableActions").isEmpty());
    }

    /**
     * 未结束请求可以取消。
     */
    @Test
    void engineerCanCancelUnfinishedRequest() throws Exception {
        // 先登录并提交一条会停在等待确认的请求，避免实现太快结束。
        String token = login();
        String requestId = submitWaitingConfirm(token);

        // 取消后状态变为 CANCELLED。
        mockMvc.perform(post("/api/v1/requests/" + requestId + "/cancel")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    /**
     * 已有未结束请求时，第二条提交返回 409。
     */
    @Test
    void secondUnfinishedRequestIsRejected() throws Exception {
        // 先提交一条会停在等待确认的请求，占用全局锁。
        String token = login();
        submitWaitingConfirm(token);

        // 第二条应被拒绝，不排队。
        mockMvc.perform(post("/api/v1/requests")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "repositoryId":"%s",
                                  "title":"第二条研发请求",
                                  "rawRequest":"这条应该被拒绝"
                                }
                                """.formatted(SAMPLE_REPOSITORY_ID)))
                .andExpect(status().isConflict());
    }

    /**
     * 提交研发请求后，工程师能查到提交审计。
     */
    @Test
    void submittedRequestWritesAuditLog() throws Exception {
        // 先登录并提交一条请求。
        String token = login();
        String requestId = submit(token);

        // 从对外查询接口读取该请求的审计记录。
        mockMvc.perform(get("/api/v1/requests/" + requestId + "/audit")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                // 提交动作必须留下 REQUEST_SUBMIT。
                .andExpect(jsonPath("$[0].action").value("REQUEST_SUBMIT"))
                .andExpect(jsonPath("$[0].requestId").value(requestId));
    }

    /**
     * 取消研发请求后，工程师能查到取消审计。
     */
    @Test
    void cancelledRequestWritesAuditLog() throws Exception {
        // 先登录并提交一条会停在等待确认的请求。
        String token = login();
        String requestId = submitWaitingConfirm(token);

        // 取消该请求。
        mockMvc.perform(post("/api/v1/requests/" + requestId + "/cancel")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        // 审计里应先有提交，再有取消。
        mockMvc.perform(get("/api/v1/requests/" + requestId + "/audit")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].action").value("REQUEST_SUBMIT"))
                .andExpect(jsonPath("$[1].action").value("REQUEST_CANCEL"))
                .andExpect(jsonPath("$[1].requestId").value(requestId));
    }

    /**
     * 取消后可以再提交下一条研发请求。
     */
    @Test
    void cancelledRequestAllowsSubmittingAnother() throws Exception {
        // 先提交并取消一条会停在等待确认的请求。
        String token = login();
        String requestId = submitWaitingConfirm(token);

        mockMvc.perform(post("/api/v1/requests/" + requestId + "/cancel")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        // 锁释放后，新请求应能提交成功。
        mockMvc.perform(post("/api/v1/requests")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "repositoryId":"%s",
                                  "title":"取消后再提交",
                                  "rawRequest":"取消后应能提交新的研发请求"
                                }
                                """.formatted(SAMPLE_REPOSITORY_ID)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("取消后再提交"))
                .andExpect(jsonPath("$.status").value("SUBMITTED"));
    }

    /**
     * 等待请求进入负责人规划。
     *
     * @param token     登录令牌
     * @param requestId 研发请求 ID
     */
    private void waitUntilPlanning(String token, String requestId) throws Exception {
        // 异步规划最多等 5 秒。
        for (int i = 0; i < 25; i++) {
            MvcResult result = mockMvc.perform(get("/api/v1/requests/" + requestId)
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andReturn();
            String current = objectMapper.readTree(result.getResponse().getContentAsString()).get("status").asText();
            // 离开 SUBMITTED 即说明负责人已经接手。
            if (!"SUBMITTED".equals(current)) {
                return;
            }
            Thread.sleep(200);
        }
        throw new AssertionError("请求未进入负责人规划");
    }

    /**
     * 等待请求完成。
     *
     * @param token     登录令牌
     * @param requestId 研发请求 ID
     */
    private void waitUntilCompleted(String token, String requestId) throws Exception {
        // 异步实现最多等 15 秒。
        for (int i = 0; i < 75; i++) {
            MvcResult result = mockMvc.perform(get("/api/v1/requests/" + requestId)
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andReturn();
            String current = objectMapper.readTree(result.getResponse().getContentAsString()).get("status").asText();
            // 进入完成态时停止轮询。
            if ("COMPLETED".equals(current)) {
                return;
            }
            Thread.sleep(200);
        }
        throw new AssertionError("请求未在时限内完成");
    }

    /**
     * 提交一条示例研发请求，返回请求 ID。
     *
     * @param token 登录令牌
     * @return 新建请求 ID
     */
    private String submit(String token) throws Exception {
        // 调用提交接口并确认创建成功。
        MvcResult result = mockMvc.perform(post("/api/v1/requests")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "repositoryId":"%s",
                                  "title":"给事项列表增加筛选",
                                  "rawRequest":"给示例事项列表增加按状态筛选"
                                }
                                """.formatted(SAMPLE_REPOSITORY_ID)))
                .andExpect(status().isCreated())
                .andReturn();
        // 从响应中取出请求 ID，供后续详情和取消使用。
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText();
    }

    /**
     * 提交一条会停在等待确认的请求，返回请求 ID。
     *
     * @param token 登录令牌
     * @return 新建请求 ID
     */
    private String submitWaitingConfirm(String token) throws Exception {
        // 调用提交接口并确认创建成功。
        MvcResult result = mockMvc.perform(post("/api/v1/requests")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "repositoryId":"%s",
                                  "title":"给列表加筛选",
                                  "rawRequest":"请确认方案：给示例事项列表增加按状态筛选"
                                }
                                """.formatted(SAMPLE_REPOSITORY_ID)))
                .andExpect(status().isCreated())
                .andReturn();
        // 从响应中取出请求 ID。
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText();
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
