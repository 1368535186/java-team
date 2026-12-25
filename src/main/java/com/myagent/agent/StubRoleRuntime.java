package com.myagent.agent;

import com.myagent.plan.po.PlannedTaskPO;
import com.myagent.repository.po.RepositoryBindingPO;
import com.myagent.request.po.DevelopmentRequestPO;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 测试用角色替身。按角色返回固定中文产物，避免测试依赖真实模型。
 */
@Component
@ConditionalOnProperty(name = "myagent.lead.runtime", havingValue = "stub")
public class StubRoleRuntime implements RoleRuntime {

    /**
     * 按角色给出可控中文产物。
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
        // 需求角色产出中文需求澄清。
        if ("REQUIREMENT".equals(task.getRole())) {
            return new RoleResult(
                    "REQUIREMENT_CLARIFICATION",
                    "需求澄清",
                    "目标：给示例事项列表增加按状态筛选。验收：能按状态看到对应事项。"
            );
        }
        // 产品角色产出中文产品方案。
        if ("PRODUCT".equals(task.getRole())) {
            return new RoleResult(
                    "PRODUCT_PLAN",
                    "产品方案",
                    "列表页增加状态筛选，默认展示全部事项，选择状态后只显示对应事项。"
            );
        }
        // 本工单不执行后端、前端和测试角色。
        throw new IllegalStateException("当前工单不执行角色：" + task.getRole());
    }
}
