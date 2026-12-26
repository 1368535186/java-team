package com.myagent.agent;

import com.myagent.plan.po.PlannedTaskPO;
import com.myagent.repository.po.RepositoryBindingPO;
import com.myagent.request.po.DevelopmentRequestPO;

/**
 * 需求和产品等角色的运行时。按分派任务产出中文产物。
 */
public interface RoleRuntime {

    /**
     * 执行一条已分派任务。
     *
     * @param request          研发请求
     * @param repository       目标仓库
     * @param task             分派任务
     * @param currentArtifacts 当前已有产物摘要
     * @param memorySummary    已确认记忆摘要
     * @param knowledgeSummary 仓库文档检索摘要
     * @return 角色产物
     */
    RoleResult execute(
            DevelopmentRequestPO request,
            RepositoryBindingPO repository,
            PlannedTaskPO task,
            String currentArtifacts,
            String memorySummary,
            String knowledgeSummary
    );
}
