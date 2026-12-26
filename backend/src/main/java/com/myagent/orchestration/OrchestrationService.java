package com.myagent.orchestration;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.myagent.agent.LeadDecision;
import com.myagent.agent.LeadRuntime;
import com.myagent.agent.PlannedTaskDraft;
import com.myagent.agent.RoleResult;
import com.myagent.agent.RoleRuntime;
import com.myagent.artifact.mapper.ArtifactMapper;
import com.myagent.artifact.po.ArtifactPO;
import com.myagent.confirmation.mapper.ConfirmationGateMapper;
import com.myagent.confirmation.po.ConfirmationGatePO;
import com.myagent.event.ProgressEventService;
import com.myagent.execution.TestExecutionService;
import com.myagent.git.GitService;
import com.myagent.memory.mapper.MemoryEntryMapper;
import com.myagent.memory.po.MemoryEntryPO;
import com.myagent.orchestration.mapper.CollaborationRunMapper;
import com.myagent.orchestration.po.CollaborationRunPO;
import com.myagent.plan.mapper.LeadPlanMapper;
import com.myagent.plan.mapper.PlannedTaskMapper;
import com.myagent.plan.po.LeadPlanPO;
import com.myagent.plan.po.PlannedTaskPO;
import com.myagent.repository.mapper.RepositoryBindingMapper;
import com.myagent.repository.po.RepositoryBindingPO;
import com.myagent.request.mapper.ActiveRequestLockMapper;
import com.myagent.request.mapper.DevelopmentRequestMapper;
import com.myagent.request.po.ActiveRequestLockPO;
import com.myagent.request.po.DevelopmentRequestPO;
import com.myagent.workspace.WorkspaceService;
import com.myagent.workspace.po.WorkspaceSnapshotPO;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;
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
    /** 分派任务表访问。 */
    private final PlannedTaskMapper plannedTaskMapper;
    /** 产物表访问。 */
    private final ArtifactMapper artifactMapper;
    /** 角色执行表访问。 */
    private final CollaborationRunMapper collaborationRunMapper;
    /** 确认门表访问。 */
    private final ConfirmationGateMapper confirmationGateMapper;
    /** 负责人运行时。 */
    private final LeadRuntime leadRuntime;
    /** 需求和产品角色运行时。 */
    private final RoleRuntime roleRuntime;
    /** 进度事件服务。 */
    private final ProgressEventService progressEventService;
    /** 正式记忆表访问。 */
    private final MemoryEntryMapper memoryEntryMapper;
    /** 工作区服务。 */
    private final WorkspaceService workspaceService;
    /** 测试执行服务。 */
    private final TestExecutionService testExecutionService;
    /** Git 服务。 */
    private final GitService gitService;

    /**
     * 注入编排所需的 Mapper 和负责人运行时。
     *
     * @param developmentRequestMapper 研发请求表访问
     * @param activeRequestLockMapper  全局锁表访问
     * @param repositoryBindingMapper  仓库绑定表访问
     * @param leadPlanMapper           负责人计划表访问
     * @param plannedTaskMapper        分派任务表访问
     * @param artifactMapper           产物表访问
     * @param collaborationRunMapper   角色执行表访问
     * @param confirmationGateMapper   确认门表访问
     * @param leadRuntime              负责人运行时
     * @param roleRuntime              需求和产品角色运行时
     * @param progressEventService     进度事件服务
     * @param memoryEntryMapper        正式记忆表访问
     * @param workspaceService         工作区服务
     * @param testExecutionService     测试执行服务
     * @param gitService               Git 服务
     */
    public OrchestrationService(
            DevelopmentRequestMapper developmentRequestMapper,
            ActiveRequestLockMapper activeRequestLockMapper,
            RepositoryBindingMapper repositoryBindingMapper,
            LeadPlanMapper leadPlanMapper,
            PlannedTaskMapper plannedTaskMapper,
            ArtifactMapper artifactMapper,
            CollaborationRunMapper collaborationRunMapper,
            ConfirmationGateMapper confirmationGateMapper,
            LeadRuntime leadRuntime,
            RoleRuntime roleRuntime,
            ProgressEventService progressEventService,
            MemoryEntryMapper memoryEntryMapper,
            WorkspaceService workspaceService,
            TestExecutionService testExecutionService,
            GitService gitService
    ) {
        // 保存研发请求表访问。
        this.developmentRequestMapper = developmentRequestMapper;
        // 保存全局锁表访问。
        this.activeRequestLockMapper = activeRequestLockMapper;
        // 保存仓库绑定表访问。
        this.repositoryBindingMapper = repositoryBindingMapper;
        // 保存负责人计划表访问。
        this.leadPlanMapper = leadPlanMapper;
        // 保存分派任务表访问。
        this.plannedTaskMapper = plannedTaskMapper;
        // 保存产物表访问。
        this.artifactMapper = artifactMapper;
        // 保存角色执行表访问。
        this.collaborationRunMapper = collaborationRunMapper;
        // 保存确认门表访问。
        this.confirmationGateMapper = confirmationGateMapper;
        // 保存负责人运行时。
        this.leadRuntime = leadRuntime;
        // 保存角色运行时。
        this.roleRuntime = roleRuntime;
        // 保存进度事件服务。
        this.progressEventService = progressEventService;
        // 保存正式记忆表访问。
        this.memoryEntryMapper = memoryEntryMapper;
        // 保存工作区服务。
        this.workspaceService = workspaceService;
        // 保存测试执行服务。
        this.testExecutionService = testExecutionService;
        // 保存 Git 服务。
        this.gitService = gitService;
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
        progressEventService.append(requestId, ProgressEventService.STATUS_CHANGED, "PLANNING");

        // 首次规划不带补充回答。
        planRequest(request, null, 1);
    }

    /**
     * 工程师补充回答后，负责人重新规划。
     *
     * @param requestId 研发请求 ID
     */
    @Async
    @Transactional
    public void replan(UUID requestId) {
        // 重新读出请求，避免使用回答时的过期状态。
        DevelopmentRequestPO request = developmentRequestMapper.selectById(requestId);
        // 请求不存在或已结束时不再规划。
        if (request == null || TERMINAL_STATUSES.contains(request.getStatus())) {
            return;
        }
        // 进入负责人规划阶段。
        request.setStatus("PLANNING");
        request.setCurrentGate("NONE");
        request.setUpdatedAt(OffsetDateTime.now());
        developmentRequestMapper.updateById(request);
        // 重规划带上最近一次补充回答，并递增负责人执行序号。
        planRequest(request, latestEngineerReply(requestId), nextLeadAttempt(requestId));
    }

    /**
     * 执行一次负责人规划，并按结果落计划、追问或直接回答。
     *
     * @param request       研发请求
     * @param engineerReply 工程师补充回答
     * @param attemptNo     负责人本次执行序号
     */
    private void planRequest(DevelopmentRequestPO request, String engineerReply, int attemptNo) {
        UUID requestId = request.getId();
        // 读取目标仓库，作为负责人输入。
        RepositoryBindingPO repository = repositoryBindingMapper.selectById(request.getRepositoryId());
        // 记下负责人本次执行。
        CollaborationRunPO run = startLeadRun(request, attemptNo);
        try {
            // 让负责人判断直接回答、追问还是任务计划。
            LeadDecision decision = leadRuntime.decide(request, repository, engineerReply, attemptNo);
            // 规划期间如果工程师已取消，就停止后续写入。
            DevelopmentRequestPO latest = developmentRequestMapper.selectById(requestId);
            if (latest == null || TERMINAL_STATUSES.contains(latest.getStatus())) {
                finishRun(run, "SKIPPED", "请求已结束，停止规划", null);
                return;
            }
            if (LeadDecision.ASK_ENGINEER.equals(decision.mode())) {
                // 追问时先不落任务计划，请求停在等待补充。
                waitForEngineerReply(latest, run, decision);
                return;
            }
            // 新计划生效前，把旧的有效计划标为已被替代。
            int versionNo = supersedeActivePlan(requestId);
            // 把本版计划写成当前有效计划。
            savePlan(latest, decision, versionNo);
            if (LeadDecision.DIRECT_ANSWER.equals(decision.mode())) {
                // 直接回答：写产物、结束请求、释放锁。
                completeDirectAnswer(latest, run, decision);
            } else {
                // 任务计划只执行被分派的需求和产品角色。
                latest.setPlanMode(LeadDecision.TASK_PLAN);
                latest.setCurrentGate("NONE");
                latest.setUpdatedAt(OffsetDateTime.now());
                developmentRequestMapper.updateById(latest);
                finishRun(run, "SUCCEEDED", decision.summary(), null);
                executeAssignedAnalysisRoles(latest, repository);
                // 负责人要求确认时，等产品方案写出后再停住后续任务。
                DevelopmentRequestPO afterRoles = developmentRequestMapper.selectById(requestId);
                if (afterRoles != null && !TERMINAL_STATUSES.contains(afterRoles.getStatus())
                        && decision.confirmWhenNeeded()) {
                    waitForConfirmation(afterRoles, run, decision);
                } else if (afterRoles != null && !TERMINAL_STATUSES.contains(afterRoles.getStatus())
                        && decision.needsCodeChange()) {
                    // 需要改代码时创建独立工作分支，主工作区保持不动。
                    createWorkBranch(afterRoles, repository);
                    // 重新读出请求，确保工作区路径已经写回。
                    DevelopmentRequestPO withWorkspace = developmentRequestMapper.selectById(requestId);
                    if (withWorkspace != null && !TERMINAL_STATUSES.contains(withWorkspace.getStatus())) {
                        // 被分派的后端和前端只在工作区改代码。
                        executeAssignedCodeRoles(withWorkspace, repository);
                        // 改完代码后执行测试；失败则不得提交。
                        runTestsAndGateCommit(withWorkspace, repository);
                    }
                }
            }
        } catch (Exception ex) {
            // 规划失败时把请求标为失败并释放锁，避免一直占着。
            failRequest(requestId, run, ex.getMessage());
        }
    }

    /**
     * 为改代码请求创建独立工作分支，并把分支信息写回请求。
     *
     * @param request    研发请求
     * @param repository 目标仓库
     */
    private void createWorkBranch(DevelopmentRequestPO request, RepositoryBindingPO repository) {
        // 已经有工作分支时不再重复创建。
        if (request.getWorkBranch() != null && !request.getWorkBranch().isBlank()) {
            return;
        }
        // 从默认分支拉出独立 worktree，主工作区保持不动。
        WorkspaceSnapshotPO snapshot = workspaceService.create(request, repository);
        // 把工作分支和路径写回请求，方便详情接口返回。
        request.setWorkBranch(snapshot.getWorkBranch());
        request.setWorktreePath(snapshot.getWorktreePath());
        request.setBaseCommit(snapshot.getBaseCommit());
        request.setHeadCommit(snapshot.getHeadCommit());
        request.setUpdatedAt(OffsetDateTime.now());
        developmentRequestMapper.updateById(request);
        // 记下工作分支已创建。
        progressEventService.append(
                request.getId(),
                ProgressEventService.STATUS_CHANGED,
                "已创建工作分支 " + snapshot.getWorkBranch()
        );
    }

    /**
     * 创建负责人执行记录。
     *
     * @param request   研发请求
     * @param attemptNo 负责人本次执行序号
     * @return 执行记录
     */
    private CollaborationRunPO startLeadRun(DevelopmentRequestPO request, int attemptNo) {
        // 组装负责人执行记录。
        CollaborationRunPO run = new CollaborationRunPO();
        run.setId(UUID.randomUUID());
        run.setRequestId(request.getId());
        run.setRole("LEAD");
        run.setAttemptNo(attemptNo);
        run.setStatus("RUNNING");
        run.setAgentUserId(request.getEngineerId().toString());
        run.setAgentSessionId(request.getId() + ":LEAD:" + attemptNo);
        run.setInputSummary(request.getTitle());
        run.setStartedAt(OffsetDateTime.now());
        collaborationRunMapper.insert(run);
        return run;
    }

    /**
     * 计算负责人下一次执行序号。
     *
     * @param requestId 研发请求 ID
     * @return 下一次执行序号
     */
    private int nextLeadAttempt(UUID requestId) {
        // 查出该请求已有的负责人执行次数。
        Long count = collaborationRunMapper.selectCount(
                Wrappers.lambdaQuery(CollaborationRunPO.class)
                        .eq(CollaborationRunPO::getRequestId, requestId)
                        .eq(CollaborationRunPO::getRole, "LEAD")
        );
        // 下一次从已有次数加一。
        return count.intValue() + 1;
    }

    /**
     * 计算某个角色下一次执行序号。
     *
     * @param requestId 研发请求 ID
     * @param role      角色
     * @return 下一次执行序号
     */
    private int nextRoleAttempt(UUID requestId, String role) {
        // 查出该请求该角色已有的执行次数。
        Long count = collaborationRunMapper.selectCount(
                Wrappers.lambdaQuery(CollaborationRunPO.class)
                        .eq(CollaborationRunPO::getRequestId, requestId)
                        .eq(CollaborationRunPO::getRole, role)
        );
        // 下一次从已有次数加一。
        return count.intValue() + 1;
    }

    /**
     * 读取最近一次已确认的工程师补充回答。
     *
     * @param requestId 研发请求 ID
     * @return 补充回答，没有时为空
     */
    private String latestEngineerReply(UUID requestId) {
        // 查出最近一次已处理的补充提问。
        ConfirmationGatePO gate = confirmationGateMapper.selectOne(
                Wrappers.lambdaQuery(ConfirmationGatePO.class)
                        .eq(ConfirmationGatePO::getRequestId, requestId)
                        .eq(ConfirmationGatePO::getGateType, "ENGINEER_REPLY")
                        .eq(ConfirmationGatePO::getStatus, "CONFIRMED")
                        .orderByDesc(ConfirmationGatePO::getDecidedAt)
                        .last("LIMIT 1")
        );
        // 没有补充回答时返回空。
        return gate == null ? null : gate.getComment();
    }

    /**
     * 把当前有效计划标为已被替代，并返回下一版版本号。
     *
     * @param requestId 研发请求 ID
     * @return 下一版计划版本号
     */
    private int supersedeActivePlan(UUID requestId) {
        // 查出当前有效计划。
        LeadPlanPO active = leadPlanMapper.selectOne(
                Wrappers.lambdaQuery(LeadPlanPO.class)
                        .eq(LeadPlanPO::getRequestId, requestId)
                        .eq(LeadPlanPO::getStatus, "ACTIVE")
        );
        // 没有旧计划时，新计划从第 1 版开始。
        if (active == null) {
            return 1;
        }
        // 旧计划保留，只改状态，不覆盖内容。
        active.setStatus("SUPERSEDED");
        leadPlanMapper.updateById(active);
        // 新计划使用下一版本号。
        return active.getVersionNo() + 1;
    }

    /**
     * 保存当前有效的负责人计划。
     *
     * @param request   研发请求
     * @param decision  规划结果
     * @param versionNo 计划版本号
     */
    private void savePlan(DevelopmentRequestPO request, LeadDecision decision, int versionNo) {
        // 直接回答不改代码；任务计划按负责人判断是否改代码。
        LeadPlanPO plan = new LeadPlanPO();
        plan.setId(UUID.randomUUID());
        plan.setRequestId(request.getId());
        plan.setVersionNo(versionNo);
        plan.setMode(decision.mode());
        plan.setSummary(decision.summary() == null || decision.summary().isBlank() ? "负责人已完成规划" : decision.summary());
        plan.setNeedsCodeChange(decision.needsCodeChange());
        plan.setConfirmWhenNeeded(decision.confirmWhenNeeded());
        plan.setStatus("ACTIVE");
        plan.setCreatedAt(OffsetDateTime.now());
        leadPlanMapper.insert(plan);
        // 只写入本次分派的任务，未出现的角色不会开工。
        int sortNo = 1;
        for (PlannedTaskDraft draft : decision.tasks()) {
            PlannedTaskPO task = new PlannedTaskPO();
            task.setId(UUID.randomUUID());
            task.setRequestId(request.getId());
            task.setPlanId(plan.getId());
            task.setRole(draft.role());
            task.setTitle(draft.title());
            task.setInstruction(draft.instruction());
            task.setStatus("PENDING");
            task.setSortNo(sortNo++);
            task.setCreatedAt(OffsetDateTime.now());
            task.setUpdatedAt(OffsetDateTime.now());
            plannedTaskMapper.insert(task);
        }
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
     * 信息不足时把请求停在等待补充。
     *
     * @param request  研发请求
     * @param run      负责人执行记录
     * @param decision 规划结果
     */
    private void waitForEngineerReply(DevelopmentRequestPO request, CollaborationRunPO run, LeadDecision decision) {
        // 请求停在等待工程师补充，确认门记为 ENGINEER_REPLY。
        request.setStatus("WAITING_ENGINEER_REPLY");
        request.setCurrentGate("ENGINEER_REPLY");
        request.setPlanMode(LeadDecision.TASK_PLAN);
        request.setUpdatedAt(OffsetDateTime.now());
        developmentRequestMapper.updateById(request);
        // 追问时先落一版空任务计划，重规划时再替代它。
        int versionNo = supersedeActivePlan(request.getId());
        savePlan(request, LeadDecision.taskPlan(
                decision.question() == null || decision.question().isBlank()
                        ? "信息不足，需要工程师补充"
                        : decision.question(),
                List.of(),
                false
        ), versionNo);
        // 写入待补充确认门，工程师回答后才能继续。
        ConfirmationGatePO gate = new ConfirmationGatePO();
        gate.setId(UUID.randomUUID());
        gate.setRequestId(request.getId());
        gate.setGateType("ENGINEER_REPLY");
        gate.setReason(decision.question() == null || decision.question().isBlank()
                ? "信息不足，需要工程师补充"
                : decision.question());
        gate.setStatus("PENDING");
        gate.setCreatedAt(OffsetDateTime.now());
        confirmationGateMapper.insert(gate);
        finishRun(run, "SUCCEEDED", decision.question(), null);
    }

    /**
     * 负责人发起确认后，把请求停在等待确认。
     *
     * @param request  研发请求
     * @param run      负责人执行记录
     * @param decision 规划结果
     */
    private void waitForConfirmation(DevelopmentRequestPO request, CollaborationRunPO run, LeadDecision decision) {
        // 确认门指向角色已经写出的产品方案草稿。
        ArtifactPO productPlan = latestArtifact(request.getId(), "PRODUCT_PLAN");
        if (productPlan == null) {
            throw new IllegalStateException("产品方案尚未写出，不能发起确认");
        }
        // 请求停在等待确认，后续实现任务保持 PENDING。
        request.setStatus("WAITING_CONFIRM");
        request.setPlanMode(LeadDecision.TASK_PLAN);
        request.setCurrentGate("CONFIRM");
        request.setUpdatedAt(OffsetDateTime.now());
        developmentRequestMapper.updateById(request);
        // 写入待确认门，指向待确认的产品方案。
        ConfirmationGatePO gate = new ConfirmationGatePO();
        gate.setId(UUID.randomUUID());
        gate.setRequestId(request.getId());
        gate.setGateType("PLAN");
        gate.setReason("产品方案需要工程师确认后才能继续");
        gate.setArtifactId(productPlan.getId());
        gate.setStatus("PENDING");
        gate.setCreatedAt(OffsetDateTime.now());
        confirmationGateMapper.insert(gate);
        // 进入等待确认后推送进度。
        progressEventService.append(request.getId(), ProgressEventService.STATUS_CHANGED, "WAITING_CONFIRM");
        progressEventService.append(request.getId(), ProgressEventService.WAITING_CONFIRM, "产品方案需要工程师确认");
    }

    /**
     * 执行测试并守住“失败不得提交”。
     *
     * @param request    研发请求
     * @param repository 目标仓库
     */
    private void runTestsAndGateCommit(DevelopmentRequestPO request, RepositoryBindingPO repository) {
        // 重新读出请求，避免使用过期状态。
        DevelopmentRequestPO latest = developmentRequestMapper.selectById(request.getId());
        // 请求已结束时不再跑测试。
        if (latest == null || TERMINAL_STATUSES.contains(latest.getStatus())) {
            return;
        }
        // 只取当前有效计划下的任务。
        LeadPlanPO plan = leadPlanMapper.selectOne(
                Wrappers.lambdaQuery(LeadPlanPO.class)
                        .eq(LeadPlanPO::getRequestId, latest.getId())
                        .eq(LeadPlanPO::getStatus, "ACTIVE")
        );
        if (plan != null) {
            // 被分派的测试角色先写出测试报告。
            List<PlannedTaskPO> tasks = plannedTaskMapper.selectList(
                    Wrappers.lambdaQuery(PlannedTaskPO.class)
                            .eq(PlannedTaskPO::getPlanId, plan.getId())
                            .orderByAsc(PlannedTaskPO::getSortNo)
            );
            for (PlannedTaskPO task : tasks) {
                // 只执行测试角色。
                if ("TEST".equals(task.getRole())) {
                    executeRoleTask(latest, repository, task);
                }
            }
        }
        // 在请求工作区执行测试。
        boolean passed = testExecutionService.run(latest);
        if (!passed) {
            // 测试失败时进入返工，并且不提交工作分支。
            latest.setStatus("REWORKING");
            latest.setUpdatedAt(OffsetDateTime.now());
            developmentRequestMapper.updateById(latest);
            progressEventService.append(latest.getId(), ProgressEventService.STATUS_CHANGED, "REWORKING");
            progressEventService.append(latest.getId(), "FAILED", "测试未通过，不能提交");
            // 只返工当前计划里受影响的改代码角色和测试角色。
            executeAssignedCodeRoles(latest, repository);
            latest = developmentRequestMapper.selectById(latest.getId());
            // 返工期间如果请求已结束，就停止后续测试。
            if (latest == null || TERMINAL_STATUSES.contains(latest.getStatus())) {
                return;
            }
            // 返工后再次执行测试角色。
            if (plan != null) {
                List<PlannedTaskPO> tasks = plannedTaskMapper.selectList(
                        Wrappers.lambdaQuery(PlannedTaskPO.class)
                                .eq(PlannedTaskPO::getPlanId, plan.getId())
                                .orderByAsc(PlannedTaskPO::getSortNo)
                );
                for (PlannedTaskPO task : tasks) {
                    // 返工时仍然只重跑被分派的测试角色。
                    if ("TEST".equals(task.getRole())) {
                        executeRoleTask(latest, repository, task);
                    }
                }
            }
            passed = testExecutionService.run(latest);
            if (!passed) {
                // 再次失败时继续停在返工，仍然不能提交。
                latest.setStatus("REWORKING");
                latest.setUpdatedAt(OffsetDateTime.now());
                developmentRequestMapper.updateById(latest);
                return;
            }
        }
        // 测试通过后只提交到工作分支，不合并主分支。
        String headCommit = gitService.commit(latest.getWorktreePath(), "完成研发请求：" + latest.getTitle());
        latest.setHeadCommit(headCommit);
        latest.setUpdatedAt(OffsetDateTime.now());
        developmentRequestMapper.updateById(latest);
        // 提交后写出 diff 和中文变更说明，供工程师审查。
        String diff = gitService.diff(latest.getWorktreePath(), latest.getBaseCommit());
        saveArtifact(latest, null, "DIFF", "CONFIRMED", "代码改动", diff);
        saveArtifact(
                latest,
                null,
                "CHANGE_SUMMARY",
                "CONFIRMED",
                "变更说明",
                "变更说明：已在工作分支提交后端改动，测试通过。主分支未合并。"
        );
        // 变更说明写出后结束请求，主分支保持不动。
        latest.setStatus("COMPLETED");
        latest.setFinishedAt(OffsetDateTime.now());
        latest.setUpdatedAt(OffsetDateTime.now());
        developmentRequestMapper.updateById(latest);
        progressEventService.append(latest.getId(), ProgressEventService.STATUS_CHANGED, "COMPLETED");
        releaseLock(latest.getId());
    }

    /**
     * 产品方案确认后，如果计划需要改代码，就继续创建工作分支并执行实现。
     *
     * @param requestId 研发请求 ID
     */
    @Async
    @Transactional
    public void continueAfterConfirm(UUID requestId) {
        // 重新读出请求，避免使用确认时的过期状态。
        DevelopmentRequestPO request = developmentRequestMapper.selectById(requestId);
        // 请求不存在或已结束时不再继续。
        if (request == null || TERMINAL_STATUSES.contains(request.getStatus())) {
            return;
        }
        // 读取目标仓库和当前有效计划。
        RepositoryBindingPO repository = repositoryBindingMapper.selectById(request.getRepositoryId());
        LeadPlanPO plan = leadPlanMapper.selectOne(
                Wrappers.lambdaQuery(LeadPlanPO.class)
                        .eq(LeadPlanPO::getRequestId, requestId)
                        .eq(LeadPlanPO::getStatus, "ACTIVE")
        );
        // 计划不改代码时，确认后即可结束。
        if (plan == null || !Boolean.TRUE.equals(plan.getNeedsCodeChange())) {
            request.setStatus("COMPLETED");
            request.setFinishedAt(OffsetDateTime.now());
            request.setUpdatedAt(OffsetDateTime.now());
            developmentRequestMapper.updateById(request);
            releaseLock(requestId);
            return;
        }
        // 确认通过后才创建工作分支并改代码。
        createWorkBranch(request, repository);
        DevelopmentRequestPO withWorkspace = developmentRequestMapper.selectById(requestId);
        // 工作区就绪后执行被分派的实现和测试。
        if (withWorkspace != null && !TERMINAL_STATUSES.contains(withWorkspace.getStatus())) {
            executeAssignedCodeRoles(withWorkspace, repository);
            runTestsAndGateCommit(withWorkspace, repository);
        }
    }

    /**
     * 工程师退回产品方案后，只重做产品角色，并再次等待确认。
     *
     * @param requestId 研发请求 ID
     */
    @Async
    @Transactional
    public void reworkAfterReject(UUID requestId) {
        // 重新读出请求，避免使用退回时的过期状态。
        DevelopmentRequestPO request = developmentRequestMapper.selectById(requestId);
        // 请求不存在、已结束或不在返工中时不再重做。
        if (request == null || TERMINAL_STATUSES.contains(request.getStatus())
                || !"REWORKING".equals(request.getStatus())) {
            return;
        }
        // 读取目标仓库，作为产品角色输入。
        RepositoryBindingPO repository = repositoryBindingMapper.selectById(request.getRepositoryId());
        // 只取当前有效计划，旧计划不参与返工。
        LeadPlanPO plan = leadPlanMapper.selectOne(
                Wrappers.lambdaQuery(LeadPlanPO.class)
                        .eq(LeadPlanPO::getRequestId, requestId)
                        .eq(LeadPlanPO::getStatus, "ACTIVE")
        );
        // 没有有效计划时无法重做产品方案。
        if (plan == null) {
            failRequest(requestId, null, "退回后找不到当前计划，不能重做产品方案");
            return;
        }
        // 只取当前计划里的产品任务，已确认的需求澄清不重做。
        PlannedTaskPO productTask = plannedTaskMapper.selectOne(
                Wrappers.lambdaQuery(PlannedTaskPO.class)
                        .eq(PlannedTaskPO::getPlanId, plan.getId())
                        .eq(PlannedTaskPO::getRole, "PRODUCT")
                        .last("LIMIT 1")
        );
        // 本次计划没有产品角色时，退回后无法继续。
        if (productTask == null) {
            failRequest(requestId, null, "当前计划没有产品角色，不能重做产品方案");
            return;
        }
        try {
            // 记下返工进度，再只执行产品角色。
            progressEventService.append(requestId, ProgressEventService.STATUS_CHANGED, "REWORKING");
            executeRoleTask(request, repository, productTask);
            // 重新读出请求，确认返工期间没有被取消。
            DevelopmentRequestPO afterRework = developmentRequestMapper.selectById(requestId);
            if (afterRework != null && !TERMINAL_STATUSES.contains(afterRework.getStatus())) {
                // 新产品方案写出后，再次停在等待确认。
                waitForConfirmation(afterRework, null, LeadDecision.taskPlan(plan.getSummary(), List.of(), true, true));
            }
        } catch (Exception ex) {
            // 产品重做失败时结束请求，避免一直占着。
            failRequest(requestId, null, ex.getMessage());
        }
    }

    /**
     * 按当前计划执行被分派的后端和前端角色。
     *
     * @param request    研发请求
     * @param repository 目标仓库
     */
    private void executeAssignedCodeRoles(DevelopmentRequestPO request, RepositoryBindingPO repository) {
        // 改代码阶段进入执行中。
        request.setStatus("EXECUTING");
        request.setUpdatedAt(OffsetDateTime.now());
        developmentRequestMapper.updateById(request);
        progressEventService.append(request.getId(), ProgressEventService.STATUS_CHANGED, "EXECUTING");
        // 只取当前有效计划下的任务。
        LeadPlanPO plan = leadPlanMapper.selectOne(
                Wrappers.lambdaQuery(LeadPlanPO.class)
                        .eq(LeadPlanPO::getRequestId, request.getId())
                        .eq(LeadPlanPO::getStatus, "ACTIVE")
        );
        // 没有有效计划时不执行改代码角色。
        if (plan == null) {
            return;
        }
        // 按排序依次执行，未分派角色不会出现在任务里。
        List<PlannedTaskPO> tasks = plannedTaskMapper.selectList(
                Wrappers.lambdaQuery(PlannedTaskPO.class)
                        .eq(PlannedTaskPO::getPlanId, plan.getId())
                        .orderByAsc(PlannedTaskPO::getSortNo)
        );
        for (PlannedTaskPO task : tasks) {
            // 本阶段只执行后端和前端角色。
            if (!"BACKEND".equals(task.getRole()) && !"FRONTEND".equals(task.getRole())) {
                continue;
            }
            // 在工作区执行这条改代码任务。
            executeRoleTask(request, repository, task);
        }
    }

    /**
     * 按当前计划执行被分派的需求和产品角色。
     *
     * @param request    研发请求
     * @param repository 目标仓库
     */
    private void executeAssignedAnalysisRoles(DevelopmentRequestPO request, RepositoryBindingPO repository) {
        // 只取当前有效计划下的任务。
        LeadPlanPO plan = leadPlanMapper.selectOne(
                Wrappers.lambdaQuery(LeadPlanPO.class)
                        .eq(LeadPlanPO::getRequestId, request.getId())
                        .eq(LeadPlanPO::getStatus, "ACTIVE")
        );
        if (plan == null) {
            return;
        }
        // 按排序依次执行，未分派角色不会出现在任务里。
        List<PlannedTaskPO> tasks = plannedTaskMapper.selectList(
                Wrappers.lambdaQuery(PlannedTaskPO.class)
                        .eq(PlannedTaskPO::getPlanId, plan.getId())
                        .orderByAsc(PlannedTaskPO::getSortNo)
        );
        for (PlannedTaskPO task : tasks) {
            // 本工单只执行需求和产品角色。
            if (!"REQUIREMENT".equals(task.getRole()) && !"PRODUCT".equals(task.getRole())) {
                continue;
            }
            executeRoleTask(request, repository, task);
        }
    }

    /**
     * 执行一条角色任务并落产物。
     *
     * @param request    研发请求
     * @param repository 目标仓库
     * @param task       分派任务
     */
    private void executeRoleTask(DevelopmentRequestPO request, RepositoryBindingPO repository, PlannedTaskPO task) {
        // 任务进入执行中。
        task.setStatus("RUNNING");
        task.setUpdatedAt(OffsetDateTime.now());
        plannedTaskMapper.updateById(task);
        // 记下本次角色执行。
        CollaborationRunPO run = startRoleRun(request, task);
        try {
            // 角色执行前注入当前产物、已确认记忆和仓库文档摘要。
            RoleResult result = roleRuntime.execute(
                    request,
                    repository,
                    task,
                    currentArtifactSummary(request.getId()),
                    confirmedMemorySummary(request.getEngineerId()),
                    knowledgeSummary(repository)
            );
            // 需求澄清直接确认；产品方案在需要确认时先保持草稿。
            String artifactStatus = "PRODUCT_PLAN".equals(result.artifactType()) ? "DRAFT" : "CONFIRMED";
            ArtifactPO artifact = saveArtifact(
                    request,
                    run,
                    result.artifactType(),
                    artifactStatus,
                    result.title(),
                    result.contentMd()
            );
            if ("CONFIRMED".equals(artifactStatus)) {
                artifact.setConfirmedAt(OffsetDateTime.now());
                artifactMapper.updateById(artifact);
            }
            // 任务执行成功。
            task.setStatus("SUCCEEDED");
            task.setUpdatedAt(OffsetDateTime.now());
            plannedTaskMapper.updateById(task);
            finishRun(run, "SUCCEEDED", result.title(), null);
            // 角色结束后推送进度。
            progressEventService.append(request.getId(), ProgressEventService.ROLE_FINISHED, task.getRole());
        } catch (Exception ex) {
            // 角色失败时把任务标失败，并交给上层结束请求。
            task.setStatus("FAILED");
            task.setUpdatedAt(OffsetDateTime.now());
            plannedTaskMapper.updateById(task);
            finishRun(run, "FAILED", null, ex.getMessage());
            throw ex;
        }
    }

    /**
     * 创建角色执行记录。
     *
     * @param request 研发请求
     * @param task    分派任务
     * @return 执行记录
     */
    private CollaborationRunPO startRoleRun(DevelopmentRequestPO request, PlannedTaskPO task) {
        // 组装角色执行记录。
        CollaborationRunPO run = new CollaborationRunPO();
        run.setId(UUID.randomUUID());
        run.setRequestId(request.getId());
        run.setTaskId(task.getId());
        run.setRole(task.getRole());
        int attemptNo = nextRoleAttempt(request.getId(), task.getRole());
        run.setAttemptNo(attemptNo);
        run.setStatus("RUNNING");
        run.setAgentUserId(request.getEngineerId().toString());
        run.setAgentSessionId(request.getId() + ":" + task.getRole() + ":" + attemptNo);
        run.setInputSummary(task.getTitle());
        run.setStartedAt(OffsetDateTime.now());
        collaborationRunMapper.insert(run);
        // 角色开始执行时推送进度。
        progressEventService.append(request.getId(), ProgressEventService.ROLE_STARTED, task.getRole());
        return run;
    }

    /**
     * 汇总当前请求已有产物，供后续角色阅读。
     *
     * @param requestId 研发请求 ID
     * @return 产物摘要
     */
    private String currentArtifactSummary(UUID requestId) {
        // 按创建时间拼接已有产物正文。
        StringBuilder summary = new StringBuilder();
        for (ArtifactPO artifact : artifactMapper.selectList(
                Wrappers.lambdaQuery(ArtifactPO.class)
                        .eq(ArtifactPO::getRequestId, requestId)
                        .orderByAsc(ArtifactPO::getCreatedAt)
        )) {
            summary.append(artifact.getArtifactType()).append("：").append(artifact.getContentMd()).append('\n');
        }
        return summary.toString();
    }

    /**
     * 汇总当前工程师已确认记忆。
     *
     * @param engineerId 工程师 ID
     * @return 记忆摘要
     */
    private String confirmedMemorySummary(UUID engineerId) {
        // 只注入正式记忆，草稿不会出现在这里。
        StringBuilder summary = new StringBuilder();
        for (MemoryEntryPO memory : memoryEntryMapper.selectList(
                Wrappers.lambdaQuery(MemoryEntryPO.class)
                        .eq(MemoryEntryPO::getEngineerId, engineerId)
                        .orderByDesc(MemoryEntryPO::getCreatedAt)
                        .last("LIMIT 5")
        )) {
            summary.append(memory.getContent()).append('\n');
        }
        return summary.toString();
    }

    /**
     * 读取仓库文档摘要。示例仓库目录不存在时返回空。
     *
     * @param repository 目标仓库
     * @return 文档摘要
     */
    private String knowledgeSummary(RepositoryBindingPO repository) {
        // 第一版先尝试读取仓库 README，读不到就交给角色在无文档情况下继续。
        try {
            java.nio.file.Path readme = com.myagent.ProjectPaths.resolve(repository.getLocalPath()).resolve("README.md");
            if (java.nio.file.Files.exists(readme)) {
                return java.nio.file.Files.readString(readme);
            }
        } catch (Exception ignored) {
            // 文档读取失败时不阻断角色执行。
        }
        return "";
    }

    /**
     * 读取某类产物的最新一版。
     *
     * @param requestId    研发请求 ID
     * @param artifactType 产物类型
     * @return 最新产物，没有时为空
     */
    private ArtifactPO latestArtifact(UUID requestId, String artifactType) {
        // 按版本号取最新产物。
        return artifactMapper.selectOne(
                Wrappers.lambdaQuery(ArtifactPO.class)
                        .eq(ArtifactPO::getRequestId, requestId)
                        .eq(ArtifactPO::getArtifactType, artifactType)
                        .orderByDesc(ArtifactPO::getVersionNo)
                        .last("LIMIT 1")
        );
    }

    /**
     * 写入一条协作产物。
     *
     * @param request      研发请求
     * @param run          负责人执行记录
     * @param artifactType 产物类型
     * @param status       产物状态
     * @param title        标题
     * @param contentMd    中文正文
     * @return 已落库产物
     */
    private ArtifactPO saveArtifact(
            DevelopmentRequestPO request,
            CollaborationRunPO run,
            String artifactType,
            String status,
            String title,
            String contentMd
    ) {
        // 同一类型按已有版本递增，返工时可以再写一版。
        ArtifactPO latest = latestArtifact(request.getId(), artifactType);
        int versionNo = latest == null ? 1 : latest.getVersionNo() + 1;
        ArtifactPO artifact = new ArtifactPO();
        artifact.setId(UUID.randomUUID());
        artifact.setRequestId(request.getId());
        // 变更说明这类系统产物可以没有角色执行记录。
        artifact.setRunId(run == null ? null : run.getId());
        artifact.setArtifactType(artifactType);
        artifact.setVersionNo(versionNo);
        artifact.setStatus(status);
        artifact.setTitle(title);
        artifact.setContentMd(contentMd);
        artifact.setCreatedAt(OffsetDateTime.now());
        artifactMapper.insert(artifact);
        // 产物写出后推送进度。
        progressEventService.append(request.getId(), ProgressEventService.ARTIFACT_CREATED, artifactType);
        return artifact;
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
        // 没有执行记录时只结束请求，避免空指针。
        if (run != null) {
            finishRun(run, "FAILED", null, message);
        }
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
