package com.myagent.agent;

import com.myagent.repository.po.RepositoryBindingPO;
import com.myagent.request.po.DevelopmentRequestPO;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 测试用负责人替身。按原文关键字给出直接回答、追问或只分派部分角色。
 */
@Component
@ConditionalOnProperty(name = "myagent.lead.runtime", havingValue = "stub")
public class StubLeadRuntime implements LeadRuntime {

    /**
     * 按请求原文和补充回答给出可控规划结果，避免测试依赖真实模型。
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
        String raw = request.getRawRequest() == null ? "" : request.getRawRequest();
        // 测试约定：原文要求直接回答时，返回中文答复。
        if (raw.contains("请直接回答")) {
            return LeadDecision.directAnswer(
                    "只需解释，不必改仓库",
                    "这是研发小队处理台，用来提交研发请求并由负责人决定直接回答或分派角色。"
            );
        }
        // 信息不足且工程师尚未补充时，先追问。
        if (raw.contains("请补充信息") && (engineerReply == null || engineerReply.isBlank())) {
            return LeadDecision.askEngineer("请补充筛选要按哪个字段进行");
        }
        // 只改后端时，只分派后端角色。
        if (raw.contains("只改") && raw.contains("后端")) {
            return LeadDecision.taskPlan(
                    "只改后端接口，不必分派其他角色",
                    List.of(new PlannedTaskDraft("BACKEND", "修改后端查询接口", "只改示例事项列表的后端查询接口")),
                    true
            );
        }
        // 只改前端时，只分派前端角色。
        if (raw.contains("只改") && raw.contains("前端")) {
            return LeadDecision.taskPlan(
                    "只改前端页面，不必分派其他角色",
                    List.of(new PlannedTaskDraft("FRONTEND", "修改列表页", "只改示例事项列表的前端页面")),
                    true
            );
        }
        // 需要澄清和出方案时，只分派需求和产品角色。
        if (raw.contains("请澄清并给出方案")) {
            return LeadDecision.taskPlan(
                    "先澄清需求，再给出产品方案",
                    List.of(
                            new PlannedTaskDraft("REQUIREMENT", "澄清筛选需求", "澄清事项列表筛选的目标和验收标准"),
                            new PlannedTaskDraft("PRODUCT", "给出产品方案", "给出按状态筛选的产品方案")
                    ),
                    false,
                    false
            );
        }
        // 需要确认方案时，分派需求和产品，并在方案写出后等待确认。
        if (raw.contains("请确认方案")) {
            return LeadDecision.taskPlan(
                    "先澄清需求并给出产品方案，确认后再继续",
                    List.of(
                            new PlannedTaskDraft("REQUIREMENT", "澄清筛选需求", "澄清事项列表筛选的目标和验收标准"),
                            new PlannedTaskDraft("PRODUCT", "给出产品方案", "给出按状态筛选的产品方案")
                    ),
                    true,
                    true
            );
        }
        // 补充回答之后，或其他需要协作的请求，分派后端和测试。
        return LeadDecision.taskPlan(
                "需要按计划分派角色处理：" + request.getTitle(),
                List.of(
                        new PlannedTaskDraft("BACKEND", "修改后端", "按补充信息修改后端"),
                        new PlannedTaskDraft("TEST", "验证改动", "验证后端改动")
                ),
                true
        );
    }
}
