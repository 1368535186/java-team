package com.myagent.agent;

import com.myagent.plan.po.PlannedTaskPO;
import com.myagent.repository.po.RepositoryBindingPO;
import com.myagent.request.po.DevelopmentRequestPO;
import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.core.message.Msg;
import io.agentscope.harness.agent.HarnessAgent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.nio.file.Path;

/**
 * 用 AgentScope Harness 执行需求和产品角色。默认只读，不改仓库。
 */
@Component
@ConditionalOnProperty(name = "myagent.lead.runtime", havingValue = "agentscope", matchIfMissing = true)
public class AgentScopeRoleRuntime implements RoleRuntime {

    /** 需求角色系统提示。 */
    private static final String REQUIREMENT_PROMPT = """
            你是研发小队的需求角色。根据研发请求和仓库概况，写出中文需求澄清。
            内容至少包括目标、范围和验收标准。只输出 Markdown，不要解释过程。
            """;
    /** 产品角色系统提示。 */
    private static final String PRODUCT_PROMPT = """
            你是研发小队的产品角色。根据需求澄清和仓库结构，写出中文产品方案。
            内容至少包括实现方案和验收口径。只输出 Markdown，不要解释过程。
            """;

    /** 模型标识。 */
    private final String model;
    /** 工作区路径。 */
    private final String workspace;

    /**
     * 保存模型和仓库工作区配置。
     *
     * @param model     模型标识
     * @param workspace 工作区路径
     */
    public AgentScopeRoleRuntime(
            @Value("${myagent.lead.model}") String model,
            @Value("${myagent.lead.workspace}") String workspace
    ) {
        // 保存模型标识。
        this.model = model;
        // 保存工作区路径。
        this.workspace = workspace;
    }

    /**
     * 调用对应角色的 Harness，返回中文产物。
     *
     * @param request          研发请求
     * @param repository       目标仓库
     * @param task             分派任务
     * @param currentArtifacts 当前已有产物摘要
     * @param memorySummary    已确认记忆摘要
     * @param knowledgeSummary 仓库文档检索摘要
     * @return 角色产物
     */
    @Override
    public RoleResult execute(
            DevelopmentRequestPO request,
            RepositoryBindingPO repository,
            PlannedTaskPO task,
            String currentArtifacts,
            String memorySummary,
            String knowledgeSummary
    ) {
        // 只执行需求和产品角色。
        if (!"REQUIREMENT".equals(task.getRole()) && !"PRODUCT".equals(task.getRole())) {
            throw new IllegalStateException("当前工单不执行角色：" + task.getRole());
        }
        // 按角色选择系统提示和产物类型。
        boolean requirement = "REQUIREMENT".equals(task.getRole());
        HarnessAgent agent = HarnessAgent.builder()
                .name(requirement ? "requirement" : "product")
                .sysPrompt(requirement ? REQUIREMENT_PROMPT : PRODUCT_PROMPT)
                .model(model)
                .workspace(Path.of(workspace))
                .disableFilesystemTools()
                .disableShellTool()
                .disableWebTools()
                .build();
        // 组装角色输入，带上当前产物、记忆和仓库文档。
        String prompt = """
                研发请求标题：%s
                研发请求原文：%s
                目标仓库：%s
                仓库路径：%s
                分派说明：%s
                当前产物：%s
                已确认记忆：%s
                仓库文档检索：%s
                """.formatted(
                request.getTitle(),
                request.getRawRequest(),
                repository.getName(),
                repository.getLocalPath(),
                task.getInstruction(),
                blankToNone(currentArtifacts),
                blankToNone(memorySummary),
                blankToNone(knowledgeSummary)
        );
        // 每次执行使用独立会话。
        RuntimeContext ctx = RuntimeContext.builder()
                .userId(request.getEngineerId().toString())
                .sessionId(request.getId() + ":" + task.getRole() + ":1")
                .build();
        // 同步等待角色给出产物。
        Msg response = agent.call(prompt, ctx).block();
        // 模型没有返回内容时视为失败。
        if (response == null || response.getTextContent() == null || response.getTextContent().isBlank()) {
            throw new IllegalStateException(task.getRole() + " 角色没有返回产物");
        }
        // 需求角色产出需求澄清，产品角色产出产品方案。
        return new RoleResult(
                requirement ? "REQUIREMENT_CLARIFICATION" : "PRODUCT_PLAN",
                requirement ? "需求澄清" : "产品方案",
                response.getTextContent()
        );
    }

    /**
     * 空摘要显示为“无”，避免提示里出现空白段。
     *
     * @param value 原始摘要
     * @return 非空摘要
     */
    private String blankToNone(String value) {
        // 没有内容时明确写成无。
        return value == null || value.isBlank() ? "无" : value;
    }
}
