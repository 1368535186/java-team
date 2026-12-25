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

@SpringBootTest
@AutoConfigureMockMvc
class RequestApiTest {

    private static final String SAMPLE_REPOSITORY_ID = "22222222-2222-2222-2222-222222222222";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    @AfterEach
    void cancelUnfinishedRequests() throws Exception {
        String token = login();
        MvcResult result = mockMvc.perform(get("/api/v1/requests")
                        .header("Authorization", "Bearer " + token))
                .andReturn();
        if (result.getResponse().getStatus() != 200) {
            return;
        }
        JsonNode requests = objectMapper.readTree(result.getResponse().getContentAsString());
        for (JsonNode request : requests) {
            String status = request.get("status").asText();
            if (!status.equals("COMPLETED") && !status.equals("REJECTED")
                    && !status.equals("FAILED") && !status.equals("CANCELLED")) {
                mockMvc.perform(post("/api/v1/requests/" + request.get("id").asText() + "/cancel")
                        .header("Authorization", "Bearer " + token));
            }
        }
    }

    @Test
    void engineerCanSubmitRequestAndSeeItInList() throws Exception {
        String token = login();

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
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.title").value("给事项列表增加筛选"))
                .andExpect(jsonPath("$.status").value("SUBMITTED"));

        mockMvc.perform(get("/api/v1/requests")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("给事项列表增加筛选"))
                .andExpect(jsonPath("$[0].status").value("SUBMITTED"));
    }

    @Test
    void requestDetailShowsStatusAndAvailableActions() throws Exception {
        String token = login();
        String requestId = submit(token);

        mockMvc.perform(get("/api/v1/requests/" + requestId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(requestId))
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.availableActions[0]").value("CANCEL"));
    }

    @Test
    void engineerCanCancelUnfinishedRequest() throws Exception {
        String token = login();
        String requestId = submit(token);

        mockMvc.perform(post("/api/v1/requests/" + requestId + "/cancel")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    void secondUnfinishedRequestIsRejected() throws Exception {
        String token = login();
        submit(token);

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

    @Test
    void cancelledRequestAllowsSubmittingAnother() throws Exception {
        String token = login();
        String requestId = submit(token);

        mockMvc.perform(post("/api/v1/requests/" + requestId + "/cancel")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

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

    private String submit(String token) throws Exception {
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
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText();
    }

    private String login() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"demo","password":"demo123"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        return body.get("token").asText();
    }
}
