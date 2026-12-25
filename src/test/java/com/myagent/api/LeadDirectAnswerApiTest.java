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
 * 负责人直接回答：提交后进入规划，只需解释的请求由负责人作答并结束。
 */
@SpringBootTest
@AutoConfigureMockMvc
class LeadDirectAnswerApiTest {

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
     * 只需解释的请求会由负责人直接回答，工程师能看到中文答复，请求结束且没有工作分支。
     */
    @Test
    void leadDirectlyAnswersQuestionAndCompletesRequest() throws Exception {
        // 先登录。
        String token = login();
        // 提交一条只需解释、不必改仓库的请求。
        String requestId = submitQuestion(token);

        // 等待负责人规划并完成直接回答。
        JsonNode detail = waitUntilCompleted(token, requestId);
        // 直接回答完成后请求结束。
        org.junit.jupiter.api.Assertions.assertEquals("COMPLETED", detail.get("status").asText());
        // 直接回答不创建工作分支。
        org.junit.jupiter.api.Assertions.assertTrue(
                detail.get("workBranch") == null || detail.get("workBranch").isNull()
                        || detail.get("workBranch").asText().isBlank()
        );
        // 详情里应能看到中文直接回答。
        String answer = detail.path("directAnswer").asText();
        org.junit.jupiter.api.Assertions.assertFalse(answer.isBlank());
        org.junit.jupiter.api.Assertions.assertTrue(answer.matches(".*[\\u4e00-\\u9fff].*"));

        // 产物列表里也应能看到直接回答。
        mockMvc.perform(get("/api/v1/requests/" + requestId + "/artifacts")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].artifactType").value("DIRECT_ANSWER"))
                .andExpect(jsonPath("$[0].contentMd").isNotEmpty());
    }

    /**
     * 直接回答结束后可以提交下一条研发请求。
     */
    @Test
    void completedDirectAnswerAllowsSubmittingAnother() throws Exception {
        // 先完成一条直接回答。
        String token = login();
        String requestId = submitQuestion(token);
        waitUntilCompleted(token, requestId);

        // 锁释放后，新请求应能提交成功。
        mockMvc.perform(post("/api/v1/requests")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "repositoryId":"%s",
                                  "title":"直接回答后再提交",
                                  "rawRequest":"请直接回答：健康检查看什么"
                                }
                                """.formatted(SAMPLE_REPOSITORY_ID)))
                .andExpect(status().isCreated());
    }

    /**
     * 提交一条只需解释的研发请求，返回请求 ID。
     *
     * @param token 登录令牌
     * @return 新建请求 ID
     */
    private String submitQuestion(String token) throws Exception {
        // 调用提交接口并确认创建成功。
        MvcResult result = mockMvc.perform(post("/api/v1/requests")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "repositoryId":"%s",
                                  "title":"这个系统是做什么的",
                                  "rawRequest":"请直接回答：这个系统是做什么的"
                                }
                                """.formatted(SAMPLE_REPOSITORY_ID)))
                .andExpect(status().isCreated())
                .andReturn();
        // 从响应中取出请求 ID。
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText();
    }

    /**
     * 轮询详情，直到请求完成或超时。
     *
     * @param token     登录令牌
     * @param requestId 研发请求 ID
     * @return 完成后的详情 JSON
     */
    private JsonNode waitUntilCompleted(String token, String requestId) throws Exception {
        JsonNode detail = null;
        // 异步规划最多等 10 秒。
        for (int i = 0; i < 50; i++) {
            MvcResult result = mockMvc.perform(get("/api/v1/requests/" + requestId)
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andReturn();
            detail = objectMapper.readTree(result.getResponse().getContentAsString());
            // 完成后停止轮询。
            if ("COMPLETED".equals(detail.get("status").asText())) {
                return detail;
            }
            Thread.sleep(200);
        }
        throw new AssertionError("请求未在时限内完成直接回答，最后状态="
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
