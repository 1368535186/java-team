package com.myagent.agent;

import com.myagent.repository.po.RepositoryBindingPO;
import com.myagent.request.po.DevelopmentRequestPO;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 测试用负责人替身。原文包含“请直接回答”时走直接回答，否则只给出任务计划。
 */
@Component
@ConditionalOnProperty(name = "myagent.lead.runtime", havingValue = "stub")
public class StubLeadRuntime implements LeadRuntime {

    /**
     * 按请求原文给出可控规划结果，避免测试依赖真实模型。
     *
     * @param request    研发请求
     * @param repository 目标仓库
     * @return 规划结果
     */
    @Override
    public LeadDecision decide(DevelopmentRequestPO request, RepositoryBindingPO repository) {
        // 测试约定：原文要求直接回答时，返回中文答复。
        if (request.getRawRequest() != null && request.getRawRequest().contains("请直接回答")) {
            // 直接回答不改代码。
            return new LeadDecision(
                    LeadDecision.DIRECT_ANSWER,
                    "只需解释，不必改仓库",
                    "这是研发小队处理台，用来提交研发请求并由负责人决定直接回答或分派角色。"
            );
        }
        // 其他请求先停在任务计划，留给后续工单执行。
        return new LeadDecision(
                LeadDecision.TASK_PLAN,
                "需要按计划分派角色处理：" + request.getTitle(),
                null
        );
    }
}
