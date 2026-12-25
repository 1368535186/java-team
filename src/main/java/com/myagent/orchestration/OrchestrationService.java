package com.myagent.orchestration;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.myagent.agent.LeadDecision;
import com.myagent.agent.LeadRuntime;
import com.myagent.artifact.mapper.ArtifactMapper;
import com.myagent.artifact.po.ArtifactPO;
import com.myagent.orchestration.mapper.CollaborationRunMapper;
import com.myagent.orchestration.po.CollaborationRunPO;
import com.myagent.plan.mapper.LeadPlanMapper;
import com.myagent.plan.po.LeadPlanPO;
import com.myagent.repository.mapper.RepositoryBindingMapper;
import com.myagent.repository.po.RepositoryBindingPO;
import com.myagent.request.mapper.ActiveRequestLockMapper;
import com.myagent.request.mapper.DevelopmentRequestMapper;
import com.myagent.request.po.ActiveRequestLockPO;
import com.myagent.request.po.DevelopmentRequestPO;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;

/**
 * 编排服务。提交后把请求交给负责人规划；直接回答则落产物并结束请求。
 */
@Service
public class OrchestrationService {

    /** 终态请求不再继续规划。 */
    private static final Set<String> TERMINAL_STATUSES = Set.of("COMPLETED", "REJECTED", "FAILED", "CANCELLED");

    /** 研发请求表访问。 */
    private final DevelopmentRequestMapper developmentRequestMapper;
    /** 全局锁表访问。 */
    private final ActiveRequestLockMapper activeRequestLockMapper;
    /** 仓库绑定表访问。 */
    private final RepositoryBindingMapper repositoryBindingMapper;
    /** 负责人计划表访问。 */
    private final LeadPlanMapper leadPlanMapper;
    /** 产物表访问。 */
    private final ArtifactMapper artifactMapper;
    /** 角色执行表访问。 */
    private final CollaborationRunMapper collaborationRunMapper;
    /** 负责人运行时。 */
    private final LeadRuntime leadRuntime;

    /**
     * 注入编排所需的 Mapper 和负责人运行时。
     *
     * @param developmentRequestMapper 研发请求表访问
     * @param activeRequestLockMapper  全局锁表访问
     * @param repositoryBindingMapper  仓库绑定表访问
     * @param leadPlanMapper           负责人计划表访问
     * @param artifactMapper           产物表访问
     * @param collaborationRunMapper   角色执行表访问
     * @param leadRuntime              负责人运行时
     */
    public OrchestrationService(
            DevelopmentRequestMapper developmentRequestMapper,
            ActiveRequestLockMapper activeRequestLockMapper,
            RepositoryBindingMapper repositoryBindingMapper,
            LeadPlanMapper leadPlanMapper,
            ArtifactMapper artifactMapper,
            CollaborationRunMapper collaborationRunMapper,
            LeadRuntime leadRuntime
    ) {
        // 保存研发请求表访问。
        this.developmentRequestMapper = developmentRequestMapper;
        // 保存全局锁表访问。
        this.activeRequestLockMapper = activeRequestLockMapper;
        // 保存仓库绑定表访问。
        this.repositoryBindingMapper = repositoryBindingMapper;
        // 保存负责人计划表访问。
        this.leadPlanMapper = leadPlanMapper;
        // 保存产物表访问。
        this.artifactMapper = artifactMapper;
        // 保存角色执行表访问。
        this.collaborationRunMapper = collaborationRunMapper;
        // 保存负责人运行时。
        this.leadRuntime = leadRuntime;
    }

    /**
     * 异步启动负责人规划。提交接口在事务提交后调用。
     *
     * @param requestId 研发请求 ID
     */
    @Async
    @Transactional
    public void start(UUID requestId) {
        // 重新读出请求，避免使用提交时的过期状态。
        DevelopmentRequestPO request = developmentRequestMapper.selectById(requestId);
        // 请求不存在或已结束时不再规划。
        if (request == null || TERMINAL_STATUSES.contains(request.getStatus())) {
            return;
        }
        // 进入负责人规划阶段。
        request.setStatus("PLANNING");
        request.setUpdatedAt(OffsetDateTime.now());
        developmentRequestMapper.updateById(request);

        // 读取目标仓库，作为负责人输入。
        RepositoryBindingPO repository = repositoryBindingMapper.selectById(request.getRepositoryId());
        // 记下负责人本次执行。
        CollaborationRunPO run = startLeadRun(request);
        try {
            // 让负责人判断直接回答还是任务计划。
            LeadDecision decision = leadRuntime.decide(request, repository);
            // 规划期间如果工程师已取消，就停止后续写入。
            DevelopmentRequestPO latest = developmentRequestMapper.selectById(requestId);
            if (latest == null || TERMINAL_STATUSES.contains(latest.getStatus())) {
                finishRun(run, "SKIPPED", "请求已结束，停止规划", null);
                return;
            }
            // 把本版计划写成当前有效计划。
            savePlan(latest, decision);
            if (LeadDecision.DIRECT_ANSWER.equals(decision.mode())) {
                // 直接回答：写产物、结束请求、释放锁。
                completeDirectAnswer(latest, run, decision);
            } else {
                // 任务计划本工单只落计划，请求停在规划完成、等待后续执行。
                latest.setPlanMode(LeadDecision.TASK_PLAN);
                latest.setUpdatedAt(OffsetDateTime.now());
                developmentRequestMapper.updateById(latest);
                finishRun(run, "SUCCEEDED", decision.summary(), null);
            }
        } catch (Exception ex) {
            // 规划失败时把请求标为失败并释放锁，避免一直占着。
            failRequest(requestId, run, ex.getMessage());
        }
    }

    /**
     * 创建负责人执行记录。
     *
     * @param request 研发请求
     * @return 执行记录
     */
    private CollaborationRunPO startLeadRun(DevelopmentRequestPO request) {
        // 组装负责人执行记录。
        CollaborationRunPO run = new CollaborationRunPO();
        run.setId(UUID.randomUUID());
        run.setRequestId(request.getId());
        run.setRole("LEAD");
        run.setAttemptNo(1);
        run.setStatus("RUNNING");
        run.setAgentUserId(request.getEngineerId().toString());
        run.setAgentSessionId(request.getId() + ":LEAD:1");
        run.setInputSummary(request.getTitle());
        run.setStartedAt(OffsetDateTime.now());
        collaborationRunMapper.insert(run);
        return run;
    }

    /**
     * 保存当前有效的负责人计划。
     *
     * @param request  研发请求
     * @param decision 规划结果
     */
    private void savePlan(DevelopmentRequestPO request, LeadDecision decision) {
        // 直接回答不改代码；任务计划是否改代码留给后续工单细化。
        LeadPlanPO plan = new LeadPlanPO();
        plan.setId(UUID.randomUUID());
        plan.setRequestId(request.getId());
        plan.setVersionNo(1);
        plan.setMode(decision.mode());
        plan.setSummary(decision.summary() == null || decision.summary().isBlank() ? "负责人已完成规划" : decision.summary());
        plan.setNeedsCodeChange(!LeadDecision.DIRECT_ANSWER.equals(decision.mode()));
        plan.setConfirmWhenNeeded(false);
        plan.setStatus("ACTIVE");
        plan.setCreatedAt(OffsetDateTime.now());
        leadPlanMapper.insert(plan);
    }

    /**
     * 完成直接回答：写产物、结束请求并释放锁。
     *
     * @param request  研发请求
     * @param run      负责人执行记录
     * @param decision 规划结果
     */
    private void completeDirectAnswer(DevelopmentRequestPO request, CollaborationRunPO run, LeadDecision decision) {
        // 进入直接回答阶段。
        request.setStatus("ANSWERING");
        request.setPlanMode(LeadDecision.DIRECT_ANSWER);
        request.setUpdatedAt(OffsetDateTime.now());
        developmentRequestMapper.updateById(request);

        // 直接回答正文必须是中文 Markdown。
        String answer = decision.answerMd() == null || decision.answerMd().isBlank()
                ? decision.summary()
                : decision.answerMd();
        ArtifactPO artifact = new ArtifactPO();
        artifact.setId(UUID.randomUUID());
        artifact.setRequestId(request.getId());
        artifact.setRunId(run.getId());
        artifact.setArtifactType("DIRECT_ANSWER");
        artifact.setVersionNo(1);
        artifact.setStatus("CONFIRMED");
        artifact.setTitle("直接回答");
        artifact.setContentMd(answer);
        artifact.setCreatedAt(OffsetDateTime.now());
        artifact.setConfirmedAt(OffsetDateTime.now());
        artifactMapper.insert(artifact);

        // 直接回答完成后请求结束，且不创建工作分支。
        request.setStatus("COMPLETED");
        request.setFinishedAt(OffsetDateTime.now());
        request.setUpdatedAt(OffsetDateTime.now());
        developmentRequestMapper.updateById(request);
        // 释放全局锁，工程师才能提交下一条。
        releaseLock(request.getId());
        finishRun(run, "SUCCEEDED", answer, null);
    }

    /**
     * 规划失败时结束请求并释放锁。
     *
     * @param requestId 研发请求 ID
     * @param run       负责人执行记录
     * @param message   失败原因
     */
    private void failRequest(UUID requestId, CollaborationRunPO run, String message) {
        // 重新读出请求，避免覆盖取消结果。
        DevelopmentRequestPO request = developmentRequestMapper.selectById(requestId);
        if (request != null && !TERMINAL_STATUSES.contains(request.getStatus())) {
            request.setStatus("FAILED");
            request.setFailureReason(message);
            request.setFinishedAt(OffsetDateTime.now());
            request.setUpdatedAt(OffsetDateTime.now());
            developmentRequestMapper.updateById(request);
            releaseLock(requestId);
        }
        finishRun(run, "FAILED", null, message);
    }

    /**
     * 结束负责人执行记录。
     *
     * @param run           执行记录
     * @param status        结束状态
     * @param outputSummary 输出摘要
     * @param errorMessage  失败信息
     */
    private void finishRun(CollaborationRunPO run, String status, String outputSummary, String errorMessage) {
        // 写回执行结果。
        run.setStatus(status);
        run.setOutputSummary(outputSummary);
        run.setErrorMessage(errorMessage);
        run.setFinishedAt(OffsetDateTime.now());
        collaborationRunMapper.updateById(run);
    }

    /**
     * 按研发请求 ID 删除全局锁。
     *
     * @param requestId 研发请求 ID
     */
    private void releaseLock(UUID requestId) {
        // 只删除这条请求占用的锁。
        activeRequestLockMapper.delete(
                Wrappers.lambdaQuery(ActiveRequestLockPO.class)
                        .eq(ActiveRequestLockPO::getRequestId, requestId)
        );
    }
}
