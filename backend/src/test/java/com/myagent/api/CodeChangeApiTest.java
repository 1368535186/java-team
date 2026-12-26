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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 工作分支改代码，测试通过才提交。
 */
@SpringBootTest
@AutoConfigureMockMvc
class CodeChangeApiTest {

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
     * 需要改代码时会创建工作分支，主工作区保持不动。
     */
    @Test
    void codeChangeCreatesWorkBranchAndLeavesMainUntouched() throws Exception {
        // 先登录并提交一条需要改后端的请求。
        String token = login();
        String requestId = submit(token, "只改一个后端接口", "只改示例事项列表的后端查询接口");

        // 等待系统写出工作分支。
        JsonNode detail = waitUntilWorkBranch(token, requestId);
        String workBranch = detail.get("workBranch").asText();
        org.junit.jupiter.api.Assertions.assertFalse(workBranch.isBlank());
        org.junit.jupiter.api.Assertions.assertTrue(workBranch.startsWith("req/"));

        // 示例仓库主工作区仍停在 main。
        Process process = new ProcessBuilder("git", "-C", sampleRepo(), "rev-parse", "--abbrev-ref", "HEAD")
                .start();
        String branch = new String(process.getInputStream().readAllBytes()).trim();
        org.junit.jupiter.api.Assertions.assertEquals(0, process.waitFor());
        org.junit.jupiter.api.Assertions.assertEquals("main", branch);
    }

    /**
     * 后端改动只发生在请求工作区，主工作区文件保持不动。
     */
    @Test
    void codeChangeWritesOnlyInRequestWorktree() throws Exception {
        // 先登录并提交一条需要改后端的请求。
        String token = login();
        String requestId = submit(token, "只改一个后端接口", "只改示例事项列表的后端查询接口");
        waitUntilWorkBranch(token, requestId);

        // 等待后端角色在工作区改出文件。
        java.nio.file.Path worktreeFile = ProjectPaths.resolve(".worktrees")
                .resolve(requestId)
                .resolve("src/main/java/demo/ItemQuery.java");
        // 记下主工作区改动前的源文件内容。
        String original = java.nio.file.Files.readString(
                ProjectPaths.resolve("samples/item-list/src/main/java/demo/ItemQuery.java")
        );
        // 工作区文件必须相对原文发生变化。
        String worktreeContent = waitUntilFileChanged(worktreeFile, original);
        org.junit.jupiter.api.Assertions.assertNotEquals(original, worktreeContent);

        // 主工作区源文件仍与改动前一致。
        String mainContent = java.nio.file.Files.readString(
                ProjectPaths.resolve("samples/item-list/src/main/java/demo/ItemQuery.java")
        );
        org.junit.jupiter.api.Assertions.assertEquals(original, mainContent);
        Process process = new ProcessBuilder("git", "-C", sampleRepo(), "status", "--porcelain")
                .start();
        String status = new String(process.getInputStream().readAllBytes()).trim();
        org.junit.jupiter.api.Assertions.assertEquals(0, process.waitFor());
        org.junit.jupiter.api.Assertions.assertTrue(status.isBlank());
    }

    /**
     * 测试失败时不能向工作分支提交。
     */
    @Test
    void failedTestsCannotCommit() throws Exception {
        // 先登录并提交一条会让测试失败的改代码请求。
        String token = login();
        String requestId = submit(token, "验证失败不提交", "测试失败：给示例事项列表增加按状态筛选");
        waitUntilWorkBranch(token, requestId);

        // 等待请求因测试失败进入返工。
        JsonNode detail = waitUntilStatus(token, requestId, "REWORKING");
        org.junit.jupiter.api.Assertions.assertEquals("REWORKING", detail.get("status").asText());

        // 工作分支仍停在起点提交，没有新的提交。
        java.nio.file.Path worktree = ProjectPaths.resolve(".worktrees").resolve(requestId);
        Process head = new ProcessBuilder("git", "-C", worktree.toString(), "rev-parse", "HEAD").start();
        String worktreeHead = new String(head.getInputStream().readAllBytes()).trim();
        org.junit.jupiter.api.Assertions.assertEquals(0, head.waitFor());
        Process mainHead = new ProcessBuilder("git", "-C", sampleRepo(), "rev-parse", "main").start();
        String sampleMainHead = new String(mainHead.getInputStream().readAllBytes()).trim();
        org.junit.jupiter.api.Assertions.assertEquals(0, mainHead.waitFor());
        org.junit.jupiter.api.Assertions.assertEquals(sampleMainHead, worktreeHead);
    }

    /**
     * 测试通过后自动提交到工作分支，主分支保持不动。
     */
    @Test
    void passedTestsCommitToWorkBranch() throws Exception {
        // 先登录并提交一条会改代码且测试可通过的请求。
        String token = login();
        String requestId = submit(token, "给列表加筛选", "给示例事项列表增加按状态筛选");
        JsonNode detail = waitUntilWorkBranch(token, requestId);
        String workBranch = detail.get("workBranch").asText();

        // 等待工作分支出现新的提交。
        java.nio.file.Path worktree = ProjectPaths.resolve(".worktrees").resolve(requestId);
        String committedHead = waitUntilWorktreeCommitted(worktree);
        Process mainHead = new ProcessBuilder("git", "-C", sampleRepo(), "rev-parse", "main").start();
        String sampleMainHead = new String(mainHead.getInputStream().readAllBytes()).trim();
        org.junit.jupiter.api.Assertions.assertEquals(0, mainHead.waitFor());
        org.junit.jupiter.api.Assertions.assertNotEquals(sampleMainHead, committedHead);

        // 提交落在工作分支上，主工作区仍停在 main。
        Process branch = new ProcessBuilder("git", "-C", worktree.toString(), "rev-parse", "--abbrev-ref", "HEAD").start();
        String currentBranch = new String(branch.getInputStream().readAllBytes()).trim();
        org.junit.jupiter.api.Assertions.assertEquals(0, branch.waitFor());
        org.junit.jupiter.api.Assertions.assertEquals(workBranch, currentBranch);
        Process mainBranch = new ProcessBuilder("git", "-C", sampleRepo(), "rev-parse", "--abbrev-ref", "HEAD").start();
        String sampleBranch = new String(mainBranch.getInputStream().readAllBytes()).trim();
        org.junit.jupiter.api.Assertions.assertEquals(0, mainBranch.waitFor());
        org.junit.jupiter.api.Assertions.assertEquals("main", sampleBranch);
    }

    /**
     * 工程师可以查看当前 diff 和变更说明。
     */
    @Test
    void engineerCanViewDiffAndChangeSummary() throws Exception {
        // 先登录并提交一条会改代码且测试可通过的请求。
        String token = login();
        String requestId = submit(token, "给列表加筛选", "给示例事项列表增加按状态筛选");
        waitUntilWorktreeCommitted(ProjectPaths.resolve(".worktrees").resolve(requestId));

        // 当前 diff 应包含工作区里的后端改动。
        mockMvc.perform(get("/api/v1/requests/" + requestId + "/diff")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.diff").value(org.hamcrest.Matchers.containsString("按状态筛选事项")));

        // 产物列表应包含中文变更说明。
        MvcResult artifacts = mockMvc.perform(get("/api/v1/requests/" + requestId + "/artifacts")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode list = objectMapper.readTree(artifacts.getResponse().getContentAsString());
        boolean foundSummary = false;
        for (JsonNode artifact : list) {
            // 找到变更说明后确认正文是中文。
            if ("CHANGE_SUMMARY".equals(artifact.get("artifactType").asText())) {
                foundSummary = true;
                org.junit.jupiter.api.Assertions.assertTrue(
                        artifact.get("contentMd").asText().contains("变更说明")
                                || artifact.get("title").asText().contains("变更说明")
                );
            }
        }
        org.junit.jupiter.api.Assertions.assertTrue(foundSummary);
    }

    /**
     * 请求完成后，主分支不会被自动合并。
     */
    @Test
    void completedRequestDoesNotMergeMain() throws Exception {
        // 先记下主分支当前提交。
        Process before = new ProcessBuilder("git", "-C", sampleRepo(), "rev-parse", "main").start();
        String mainBefore = new String(before.getInputStream().readAllBytes()).trim();
        org.junit.jupiter.api.Assertions.assertEquals(0, before.waitFor());

        // 提交一条会改代码且测试可通过的请求，并等到完成。
        String token = login();
        String requestId = submit(token, "给列表加筛选", "给示例事项列表增加按状态筛选");
        waitUntilStatus(token, requestId, "COMPLETED");

        // 主分支提交和工作区文件都保持原样。
        Process after = new ProcessBuilder("git", "-C", sampleRepo(), "rev-parse", "main").start();
        String mainAfter = new String(after.getInputStream().readAllBytes()).trim();
        org.junit.jupiter.api.Assertions.assertEquals(0, after.waitFor());
        org.junit.jupiter.api.Assertions.assertEquals(mainBefore, mainAfter);
        Process branch = new ProcessBuilder("git", "-C", sampleRepo(), "rev-parse", "--abbrev-ref", "HEAD").start();
        String current = new String(branch.getInputStream().readAllBytes()).trim();
        org.junit.jupiter.api.Assertions.assertEquals(0, branch.waitFor());
        org.junit.jupiter.api.Assertions.assertEquals("main", current);
        String mainFile = java.nio.file.Files.readString(
                ProjectPaths.resolve("samples/item-list/src/main/java/demo/ItemQuery.java")
        );
        org.junit.jupiter.api.Assertions.assertFalse(mainFile.contains("按状态筛选事项"));
    }

    /**
     * 测试失败后只返工受影响角色，未分派角色不会开工。
     */
    @Test
    void testFailureReworksOnlyAffectedRoles() throws Exception {
        // 先登录并提交一条会让测试失败的改代码请求。
        String token = login();
        String requestId = submit(token, "验证失败后返工", "测试失败：给示例事项列表增加按状态筛选");
        waitUntilStatus(token, requestId, "REWORKING");

        // 当前计划只有后端和测试，没有需求、产品或前端。
        MvcResult planResult = mockMvc.perform(get("/api/v1/requests/" + requestId + "/plan")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode tasks = objectMapper.readTree(planResult.getResponse().getContentAsString()).get("tasks");
        org.junit.jupiter.api.Assertions.assertEquals(2, tasks.size());
        org.junit.jupiter.api.Assertions.assertEquals("BACKEND", tasks.get(0).get("role").asText());
        org.junit.jupiter.api.Assertions.assertEquals("TEST", tasks.get(1).get("role").asText());

        // 产物里不应出现未分派角色的结果。
        MvcResult artifacts = mockMvc.perform(get("/api/v1/requests/" + requestId + "/artifacts")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode list = objectMapper.readTree(artifacts.getResponse().getContentAsString());
        for (JsonNode artifact : list) {
            String type = artifact.get("artifactType").asText();
            org.junit.jupiter.api.Assertions.assertNotEquals("FRONTEND_CHANGE", type);
            org.junit.jupiter.api.Assertions.assertNotEquals("REQUIREMENT_CLARIFICATION", type);
            org.junit.jupiter.api.Assertions.assertNotEquals("PRODUCT_PLAN", type);
        }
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
     * @return 详情 JSON
     */
    private JsonNode waitUntilWorkBranch(String token, String requestId) throws Exception {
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
                return detail;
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
        // 异步改代码最多等 15 秒。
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
        throw new AssertionError("工作区文件未在时限内改动：" + file);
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
     * 轮询工作区，直到相对主分支出现新提交或超时。
     *
     * @param worktree 请求工作区
     * @return 工作区当前提交
     */
    private String waitUntilWorktreeCommitted(java.nio.file.Path worktree) throws Exception {
        Process mainHeadProcess = new ProcessBuilder("git", "-C", sampleRepo(), "rev-parse", "main").start();
        String sampleMainHead = new String(mainHeadProcess.getInputStream().readAllBytes()).trim();
        org.junit.jupiter.api.Assertions.assertEquals(0, mainHeadProcess.waitFor());
        // 异步提交最多等 15 秒。
        for (int i = 0; i < 75; i++) {
            if (java.nio.file.Files.isDirectory(worktree)) {
                Process head = new ProcessBuilder("git", "-C", worktree.toString(), "rev-parse", "HEAD").start();
                String worktreeHead = new String(head.getInputStream().readAllBytes()).trim();
                // 工作区提交已经离开主分支起点时停止轮询。
                if (head.waitFor() == 0 && !sampleMainHead.equals(worktreeHead) && !worktreeHead.isBlank()) {
                    return worktreeHead;
                }
            }
            Thread.sleep(200);
        }
        throw new AssertionError("工作分支未在时限内提交：" + worktree);
    }

    /**
     * 返回示例仓库的绝对路径，测试从 backend/ 启动时也能找到。
     *
     * @return 示例仓库路径
     */
    private String sampleRepo() {
        // 示例仓库在项目根目录的 samples 下。
        return ProjectPaths.resolve("samples/item-list").toString();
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
