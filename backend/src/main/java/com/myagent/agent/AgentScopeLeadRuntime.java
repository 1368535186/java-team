package com.myagent.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.myagent.repository.po.RepositoryBindingPO;
import com.myagent.request.po.DevelopmentRequestPO;
import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.core.message.Msg;
import io.agentscope.core.model.Model;
import io.agentscope.harness.agent.HarnessAgent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * 用 AgentScope Harness 实现的负责人。默认只读，不改仓库。
 */
@Component
@ConditionalOnProperty(name = "myagent.lead.runtime", havingValue = "agentscope", matchIfMissing = true)
public class AgentScopeLeadRuntime implements LeadRuntime {

    /** 负责人系统提示，要求输出固定 JSON。 */
    private static final String SYS_PROMPT = """
            你是研发小队的负责人。先阅读研发请求和仓库概况，再决定怎么处理。
            如果只需解释、分析或给建议，不必改仓库，就直接回答。
            如果信息不足，就向研发工程师追问。
            如果需要澄清、出方案、改代码或测试，就只分派本次真正需要的角色。
            必须只输出一段 JSON，不要 Markdown 代码块，字段如下：
            {"mode":"DIRECT_ANSWER或TASK_PLAN或ASK_ENGINEER","summary":"计划说明","answerMd":"直接回答正文","question":"追问内容","needsCodeChange":false,"confirmWhenNeeded":false,"tasks":[{"role":"BACKEND","title":"任务标题","instruction":"分派说明"}]}
            角色只能是 REQUIREMENT、PRODUCT、BACKEND、FRONTEND、TEST。
            直接回答、计划说明、追问和任务说明都必须使用中文。
            """;

    /** JSON 解析器。 */
    private final ObjectMapper objectMapper;
    /** 负责人 Harness 实例。 */
    private final HarnessAgent leadAgent;

    /**
     * 按配置创建负责人 Harness。
     *
     * @param objectMapper     JSON 解析器
     * @param leadModelFactory 按配置创建模型
     * @param workspace        工作区路径
     */
    public AgentScopeLeadRuntime(
            ObjectMapper objectMapper,
            LeadModelFactory leadModelFactory,
            @Value("${myagent.lead.workspace}") String workspace
    ) {
        // 保存 JSON 解析器。
        this.objectMapper = objectMapper;
        // 按配置文件中的 Key 创建模型，避免只认环境变量。
        Model model = leadModelFactory.create();
        // 负责人默认只读，关闭改文件、shell 和网页工具。
        this.leadAgent = HarnessAgent.builder()
                .name("lead")
                .sysPrompt(SYS_PROMPT)
                .model(model)
                .workspace(com.myagent.ProjectPaths.resolve(workspace))
                .disableFilesystemTools()
                .disableShellTool()
                .disableWebTools()
                .build();
    }

    /**
     * 调用负责人模型，解析规划 JSON。
     *
     * @param request       研发请求
     * @param repository    目标仓库
     * @param engineerReply 工程师补充回答
     * @param attemptNo     负责人本次执行序号
     * @return 规划结果
     */
    @Override
    public LeadDecision decide(
            DevelopmentRequestPO request,
            RepositoryBindingPO repository,
            String engineerReply,
            int attemptNo
    ) {
        // 组装给负责人的输入，重规划时带上工程师补充。
        String prompt = """
                研发请求标题：%s
                研发请求原文：%s
                目标仓库：%s
                仓库路径：%s
                默认分支：%s
                工程师补充回答：%s
                """.formatted(
                request.getTitle(),
                request.getRawRequest(),
                repository.getName(),
                com.myagent.ProjectPaths.resolve(repository.getLocalPath()).toString(),
                repository.getDefaultBranch(),
                engineerReply == null || engineerReply.isBlank() ? "无" : engineerReply
        );
        // 每次规划使用独立会话，避免串话。
        RuntimeContext ctx = RuntimeContext.builder()
                .userId(request.getEngineerId().toString())
                .sessionId(request.getId() + ":LEAD:" + attemptNo)
                .build();
        // 同步等待负责人给出规划结果。
        Msg response = leadAgent.call(prompt, ctx).block();
        // 模型没有返回内容时视为失败。
        if (response == null || response.getTextContent() == null || response.getTextContent().isBlank()) {
            throw new IllegalStateException("负责人没有返回规划结果");
        }
        // 从模型文本中解析 JSON。
        return parseDecision(response.getTextContent());
    }

    /**
     * 从模型文本中解析负责人计划。
     *
     * @param text 模型原文
     * @return 规划结果
     */
    private LeadDecision parseDecision(String text) {
        try {
            // 截取第一段 JSON 对象，兼容模型偶尔包裹说明文字。
            int start = text.indexOf('{');
            int end = text.lastIndexOf('}');
            if (start < 0 || end <= start) {
                throw new IllegalStateException("负责人返回的不是 JSON");
            }
            JsonNode node = objectMapper.readTree(text.substring(start, end + 1));
            // 读取计划模式。
            String mode = node.path("mode").asText();
            // 读取计划说明。
            String summary = node.path("summary").asText();
            // 读取直接回答正文。
            String answerMd = node.path("answerMd").asText();
            // 读取追问内容。
            String question = node.path("question").asText();
            // 读取是否改代码。
            boolean needsCodeChange = node.path("needsCodeChange").asBoolean(false);
            // 读取是否需要确认。
            boolean confirmWhenNeeded = node.path("confirmWhenNeeded").asBoolean(false);
            // 读取分派任务。
            List<PlannedTaskDraft> tasks = parseTasks(node.path("tasks"));
            if (LeadDecision.DIRECT_ANSWER.equals(mode)) {
                return LeadDecision.directAnswer(summary, answerMd);
            }
            if (LeadDecision.ASK_ENGINEER.equals(mode)) {
                return LeadDecision.askEngineer(question);
            }
            if (LeadDecision.TASK_PLAN.equals(mode)) {
                return LeadDecision.taskPlan(summary, tasks, needsCodeChange, confirmWhenNeeded);
            }
            throw new IllegalStateException("负责人返回了未知计划模式");
        } catch (IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("负责人规划结果无法解析", ex);
        }
    }

    /**
     * 解析任务数组。
     *
     * @param tasksNode 任务 JSON
     * @return 任务草稿
     */
    private List<PlannedTaskDraft> parseTasks(JsonNode tasksNode) {
        List<PlannedTaskDraft> tasks = new ArrayList<>();
        // 没有任务数组时返回空列表。
        if (tasksNode == null || !tasksNode.isArray()) {
            return tasks;
        }
        for (JsonNode taskNode : tasksNode) {
            // 逐条读取角色、标题和说明。
            tasks.add(new PlannedTaskDraft(
                    taskNode.path("role").asText(),
                    taskNode.path("title").asText(),
                    taskNode.path("instruction").asText()
            ));
        }
        return tasks;
    }
}
