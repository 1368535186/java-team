package com.myagent.agent;

import com.myagent.repository.po.RepositoryBindingPO;
import com.myagent.request.po.DevelopmentRequestPO;

/**
 * 负责人运行时。根据研发请求判断直接回答、追问还是分派任务。
 */
public interface LeadRuntime {

    /**
     * 阅读研发请求和仓库概况，给出负责人计划。
     *
     * @param request        研发请求
     * @param repository     目标仓库
     * @param engineerReply  工程师补充回答，首次规划时为空
     * @param attemptNo      负责人本次执行序号
     * @return 规划结果
     */
    LeadDecision decide(
            DevelopmentRequestPO request,
            RepositoryBindingPO repository,
            String engineerReply,
            int attemptNo
    );
}
