package com.myagent.request;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.myagent.artifact.ArtifactController;
import com.myagent.artifact.mapper.ArtifactMapper;
import com.myagent.artifact.po.ArtifactPO;
import com.myagent.audit.AuditController;
import com.myagent.confirmation.mapper.ConfirmationGateMapper;
import com.myagent.confirmation.po.ConfirmationGatePO;
import com.myagent.audit.AuditService;
import com.myagent.audit.po.AuditLogPO;
import com.myagent.execution.mapper.TestExecutionMapper;
import com.myagent.execution.po.TestExecutionPO;
import com.myagent.git.GitService;
import com.myagent.orchestration.OrchestrationService;
import com.myagent.plan.PlanController;
import com.myagent.plan.mapper.LeadPlanMapper;
import com.myagent.plan.mapper.PlannedTaskMapper;
import com.myagent.plan.po.LeadPlanPO;
import com.myagent.memory.MemoryController;
import com.myagent.memory.mapper.MemoryEntryMapper;
import com.myagent.memory.po.MemoryEntryPO;
import com.myagent.plan.po.PlannedTaskPO;
import com.myagent.repository.mapper.RepositoryBindingMapper;
import com.myagent.repository.po.RepositoryBindingPO;
import com.myagent.request.mapper.ActiveRequestLockMapper;
import com.myagent.request.mapper.DevelopmentRequestMapper;
import com.myagent.request.po.ActiveRequestLockPO;
import com.myagent.request.po.DevelopmentRequestPO;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 研发请求应用服务。负责提交、查询、取消，并守住“同一时间只处理一条未结束请求”。
 */
@Service
public class RequestAppService {

    /** 全局占用锁的固定键。第一版整库只允许一条进行中的研发请求。 */
    private static final String GLOBAL_LOCK_KEY = "GLOBAL";
    /** 终态：进入这些状态后，锁会释放，工程师才能提交下一条。 */
    private static final Set<String> TERMINAL_STATUSES = Set.of("COMPLETED", "REJECTED", "FAILED", "CANCELLED");

    /** 研发请求表访问。 */
    private final DevelopmentRequestMapper developmentRequestMapper;
    /** 全局锁表访问。 */
    private final ActiveRequestLockMapper activeRequestLockMapper;
    /** 仓库绑定表访问，提交前用来确认仓库存在。 */
    private final RepositoryBindingMapper repositoryBindingMapper;
    /** 关键操作审计。 */
    private final AuditService auditService;
    /** 产物表访问。 */
    private final ArtifactMapper artifactMapper;
    /** 负责人计划表访问。 */
    private final LeadPlanMapper leadPlanMapper;
    /** 分派任务表访问。 */
    private final PlannedTaskMapper plannedTaskMapper;
    /** 确认门表访问。 */
    private final ConfirmationGateMapper confirmationGateMapper;
    /** 正式记忆表访问。 */
    private final MemoryEntryMapper memoryEntryMapper;
    /** 提交后的负责人规划。 */
    private final OrchestrationService orchestrationService;
    /** Git 服务，用来读取当前 diff。 */
    private final GitService gitService;
    /** 测试执行表访问。 */
    private final TestExecutionMapper testExecutionMapper;

    /**
     * 注入研发请求、全局锁、仓库绑定 Mapper、审计、产物和编排服务。
     *
     * @param developmentRequestMapper  研发请求表访问
     * @param activeRequestLockMapper   全局锁表访问
     * @param repositoryBindingMapper   仓库绑定表访问
     * @param auditService              关键操作审计
     * @param artifactMapper            产物表访问
     * @param leadPlanMapper            负责人计划表访问
     * @param plannedTaskMapper         分派任务表访问
     * @param confirmationGateMapper    确认门表访问
     * @param memoryEntryMapper         正式记忆表访问
     * @param orchestrationService      负责人规划编排
     * @param gitService                Git 服务
     * @param testExecutionMapper       测试执行表访问
     */
    public RequestAppService(
            DevelopmentRequestMapper developmentRequestMapper,
            ActiveRequestLockMapper activeRequestLockMapper,
            RepositoryBindingMapper repositoryBindingMapper,
            AuditService auditService,
            ArtifactMapper artifactMapper,
            LeadPlanMapper leadPlanMapper,
            PlannedTaskMapper plannedTaskMapper,
            ConfirmationGateMapper confirmationGateMapper,
            MemoryEntryMapper memoryEntryMapper,
            OrchestrationService orchestrationService,
            GitService gitService,
            TestExecutionMapper testExecutionMapper
    ) {
        // 保存研发请求表访问。
        this.developmentRequestMapper = developmentRequestMapper;
        // 保存全局锁表访问。
        this.activeRequestLockMapper = activeRequestLockMapper;
        // 保存仓库绑定表访问。
        this.repositoryBindingMapper = repositoryBindingMapper;
        // 保存审计服务，提交和取消成功后追加记录。
        this.auditService = auditService;
        // 保存产物表访问。
        this.artifactMapper = artifactMapper;
        // 保存负责人计划表访问。
        this.leadPlanMapper = leadPlanMapper;
        // 保存分派任务表访问。
        this.plannedTaskMapper = plannedTaskMapper;
        // 保存确认门表访问。
        this.confirmationGateMapper = confirmationGateMapper;
        // 保存正式记忆表访问。
        this.memoryEntryMapper = memoryEntryMapper;
        // 保存编排服务，提交成功后交给负责人规划。
        this.orchestrationService = orchestrationService;
        // 保存 Git 服务，详情和 diff 查询会用到。
        this.gitService = gitService;
        // 保存测试执行表访问，详情里返回最近一次测试情况。
        this.testExecutionMapper = testExecutionMapper;
    }

    /**
     * 提交研发请求并加上全局锁。第二条未结束请求直接拒绝，不排队。
     *
     * @param request 提交内容
     * @return 新建的研发请求
     */
    @Transactional
    public RequestController.RequestResponse submit(RequestController.SubmitRequest request) {
        // 先确认目标仓库存在，避免把请求挂到无效仓库上。
        RepositoryBindingPO repository = repositoryBindingMapper.selectById(request.repositoryId());
        // 仓库不存在时不能继续提交。
        if (repository == null) {
            // 仓库不存在时按客户端错误处理。
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "可协作仓库不存在");
        }
        // 已有未结束请求或全局锁仍在时，拒绝第二条提交。
        if (hasUnfinishedRequest()) {
            // 第二条请求返回 409，不排队。
            throw unfinishedRequestConflict();
        }
        // 组装新请求。提交后状态为 SUBMITTED，计划模式尚未决定。
        DevelopmentRequestPO created = new DevelopmentRequestPO();
        // 应用侧生成请求主键。
        created.setId(UUID.randomUUID());
        // 提交人取当前登录工程师。
        created.setEngineerId(currentEngineerId());
        // 请求挂到指定仓库。
        created.setRepositoryId(request.repositoryId());
        // 写入标题。
        created.setTitle(request.title());
        // 写入原始说明。
        created.setRawRequest(request.rawRequest());
        // 新请求进入已提交状态。
        created.setStatus("SUBMITTED");
        // 负责人尚未规划，计划模式未决定。
        created.setPlanMode("UNDECIDED");
        // 当前没有待确认事项。
        created.setCurrentGate("NONE");
        try {
            // 先写入研发请求，再写入全局锁，两者必须在同一事务里。
            developmentRequestMapper.insert(created);
            // 唯一索引和全局锁一起挡住并发提交的第二条请求。
            ActiveRequestLockPO lock = new ActiveRequestLockPO();
            // 第一版锁键固定为 GLOBAL。
            lock.setLockKey(GLOBAL_LOCK_KEY);
            // 锁指向刚创建的研发请求。
            lock.setRequestId(created.getId());
            // 写入全局锁，后续提交会看到占用。
            activeRequestLockMapper.insert(lock);
        } catch (DataIntegrityViolationException ex) {
            // 并发下唯一约束冲突，对外仍按“已有未结束请求”返回 409。
            throw unfinishedRequestConflict();
        }
        // 提交成功后追加审计，和请求落库在同一事务里。
        auditService.append(
                created.getEngineerId(),
                created.getId(),
                AuditService.REQUEST_SUBMIT,
                Map.of("title", created.getTitle())
        );
        // 事务提交后再启动负责人规划，避免规划读到未提交数据。
        UUID requestId = created.getId();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                // 异步交给负责人，不在 HTTP 请求里跑完整协作。
                orchestrationService.start(requestId);
            }
        });
        // 把落库后的请求转成接口响应。
        return toResponse(created);
    }

    /**
     * 列出当前工程师的研发请求，按创建时间从新到旧。
     *
     * @return 研发请求列表
     */
    public List<RequestController.RequestResponse> list() {
        // 只查当前登录工程师自己的请求。
        UUID engineerId = currentEngineerId();
        // 按工程师过滤，并按创建时间倒序。
        return developmentRequestMapper.selectList(
                        Wrappers.lambdaQuery(DevelopmentRequestPO.class)
                                .eq(DevelopmentRequestPO::getEngineerId, engineerId)
                                .orderByDesc(DevelopmentRequestPO::getCreatedAt)
                )
                .stream()
                // 列表项不带可执行动作，动作只在详情里返回。
                .map(this::toResponse)
                // 收集成列表返回。
                .toList();
    }

    /**
     * 详情只返回当前工程师自己的请求。当前未结束时，可执行动作只有取消。
     *
     * @param requestId 研发请求 ID
     * @return 详情
     */
    public RequestController.RequestDetailResponse detail(UUID requestId) {
        // 请求不存在或不属于当前工程师时，统一按不存在处理。
        DevelopmentRequestPO request = requireOwnedRequest(requestId);
        // 详情额外带上当前可执行动作、工作分支和直接回答。
        return new RequestController.RequestDetailResponse(
                // 请求 ID。
                request.getId(),
                // 目标仓库。
                request.getRepositoryId(),
                // 标题。
                request.getTitle(),
                // 原始说明。
                request.getRawRequest(),
                // 当前状态。
                request.getStatus(),
                // 当前可执行动作。
                availableActions(request.getStatus()),
                // 工作分支，直接回答时为空。
                request.getWorkBranch(),
                // 最新直接回答正文，尚未作答时为空。
                latestDirectAnswer(request.getId()),
                // 最近一次测试状态，尚未执行时为空。
                latestTestStatus(request.getId())
        );
    }

    /**
     * 返回当前有效的负责人计划和任务。
     *
     * @param requestId 研发请求 ID
     * @return 当前计划
     */
    public PlanController.PlanResponse currentPlan(UUID requestId) {
        // 先确认请求存在且属于当前工程师。
        requireOwnedRequest(requestId);
        // 只取当前 ACTIVE 计划，旧版本即使保留也不作为当前计划返回。
        LeadPlanPO plan = leadPlanMapper.selectOne(
                Wrappers.lambdaQuery(LeadPlanPO.class)
                        .eq(LeadPlanPO::getRequestId, requestId)
                        .eq(LeadPlanPO::getStatus, "ACTIVE")
        );
        // 计划尚未写出时按尚未就绪处理，方便测试轮询。
        if (plan == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "负责人计划尚未写出");
        }
        // 按排序号取出该计划下的分派任务。
        List<PlanController.TaskResponse> tasks = plannedTaskMapper.selectList(
                        Wrappers.lambdaQuery(PlannedTaskPO.class)
                                .eq(PlannedTaskPO::getPlanId, plan.getId())
                                .orderByAsc(PlannedTaskPO::getSortNo)
                )
                .stream()
                // 转成对外查询结构。
                .map(this::toTaskResponse)
                // 收集成列表返回。
                .toList();
        // 组装当前计划响应。
        return new PlanController.PlanResponse(
                plan.getId(),
                plan.getVersionNo(),
                plan.getMode(),
                plan.getSummary(),
                plan.getNeedsCodeChange(),
                plan.getStatus(),
                tasks
        );
    }

    /**
     * 返回当前请求工作区相对起点的 diff。
     *
     * @param requestId 研发请求 ID
     * @return 当前 diff
     */
    public RequestController.DiffResponse diff(UUID requestId) {
        // 先确认请求存在且属于当前工程师。
        DevelopmentRequestPO request = requireOwnedRequest(requestId);
        // 还没有工作区时按尚未就绪处理。
        if (request.getWorktreePath() == null || request.getWorktreePath().isBlank()
                || request.getBaseCommit() == null || request.getBaseCommit().isBlank()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "当前请求还没有可查看的代码改动");
        }
        // 读取工作区相对起点提交的 diff。
        String diff = gitService.diff(request.getWorktreePath(), request.getBaseCommit());
        return new RequestController.DiffResponse(diff);
    }

    /**
     * 查出当前工程师自己请求的产物。
     *
     * @param requestId 研发请求 ID
     * @return 产物列表
     */
    public List<ArtifactController.ArtifactResponse> artifacts(UUID requestId) {
        // 先确认请求存在且属于当前工程师。
        requireOwnedRequest(requestId);
        // 按创建时间返回该请求的产物。
        return artifactMapper.selectList(
                        Wrappers.lambdaQuery(ArtifactPO.class)
                                .eq(ArtifactPO::getRequestId, requestId)
                                .orderByAsc(ArtifactPO::getCreatedAt)
                )
                .stream()
                // 转成对外查询结构。
                .map(this::toArtifactResponse)
                // 收集成列表返回。
                .toList();
    }

    /**
     * 读取该请求最新一条直接回答正文。
     *
     * @param requestId 研发请求 ID
     * @return 直接回答，没有时为空
     */
    private String latestDirectAnswer(UUID requestId) {
        // 查出直接回答产物，新的在前。
        ArtifactPO artifact = artifactMapper.selectOne(
                Wrappers.lambdaQuery(ArtifactPO.class)
                        .eq(ArtifactPO::getRequestId, requestId)
                        .eq(ArtifactPO::getArtifactType, "DIRECT_ANSWER")
                        .orderByDesc(ArtifactPO::getVersionNo)
                        .last("LIMIT 1")
        );
        // 没有直接回答时返回空。
        return artifact == null ? null : artifact.getContentMd();
    }

    /**
     * 读取该请求最近一次测试状态。
     *
     * @param requestId 研发请求 ID
     * @return 测试状态，没有时为空
     */
    private String latestTestStatus(UUID requestId) {
        // 按开始时间取最近一次测试执行。
        TestExecutionPO execution = testExecutionMapper.selectOne(
                Wrappers.lambdaQuery(TestExecutionPO.class)
                        .eq(TestExecutionPO::getRequestId, requestId)
                        .orderByDesc(TestExecutionPO::getStartedAt)
                        .last("LIMIT 1")
        );
        // 尚未执行测试时返回空。
        return execution == null ? null : execution.getStatus();
    }

    /**
     * 查出当前工程师自己请求的审计记录。
     *
     * @param requestId 研发请求 ID
     * @return 审计列表
     */
    public List<AuditController.AuditLogResponse> auditLogs(UUID requestId) {
        // 先确认请求存在且属于当前工程师。
        requireOwnedRequest(requestId);
        // 再按时间顺序返回该请求的审计。
        return auditService.listByRequestId(requestId)
                .stream()
                // 转成对外查询结构。
                .map(this::toAuditResponse)
                // 收集成列表返回。
                .toList();
    }

    /**
     * 根据状态计算当前可执行动作。终态没有动作，未结束时可以取消。
     *
     * @param status 请求状态
     * @return 可执行动作列表
     */
    private List<String> availableActions(String status) {
        // 已结束的请求不能再取消。
        if (TERMINAL_STATUSES.contains(status)) {
            // 终态没有可执行动作。
            return List.of();
        }
        // 等待补充时，工程师可以回答负责人，也可以取消。
        if ("WAITING_ENGINEER_REPLY".equals(status)) {
            return List.of("REPLY", "CANCEL");
        }
        // 等待确认时，工程师可以确认、退回或取消。
        if ("WAITING_CONFIRM".equals(status)) {
            return List.of("CONFIRM", "REJECT_CONFIRM", "CANCEL");
        }
        // 其他未结束请求当前开放取消。
        return List.of("CANCEL");
    }

    /**
     * 取消未结束请求，并释放全局锁。已结束的请求不能再取消。
     *
     * @param requestId 研发请求 ID
     * @return 取消后的研发请求
     */
    @Transactional
    public RequestController.RequestResponse cancel(UUID requestId) {
        // 只能取消自己的请求。
        DevelopmentRequestPO request = requireOwnedRequest(requestId);
        // 终态请求不能再取消。
        if (TERMINAL_STATUSES.contains(request.getStatus())) {
            // 已结束请求再取消，返回冲突。
            throw new ResponseStatusException(HttpStatus.CONFLICT, "研发请求已结束，不能取消");
        }
        // 把状态改为已取消，并记下结束时间和更新时间。
        request.setStatus("CANCELLED");
        // 记录进入终态的时间。
        request.setFinishedAt(OffsetDateTime.now());
        // 同步更新时间。
        request.setUpdatedAt(OffsetDateTime.now());
        // 把取消结果写回数据库。
        developmentRequestMapper.updateById(request);
        // 取消后释放全局锁，工程师才能再提交下一条。
        releaseLock(requestId);
        // 取消成功后追加审计，和状态更新在同一事务里。
        auditService.append(
                request.getEngineerId(),
                request.getId(),
                AuditService.REQUEST_CANCEL,
                Map.of("status", request.getStatus())
        );
        // 返回取消后的请求。
        return toResponse(request);
    }

    /**
     * 回答负责人的补充提问，并在事务提交后让负责人重新规划。
     *
     * @param requestId 研发请求 ID
     * @param reply     补充回答
     * @return 回答后的研发请求
     */
    @Transactional
    public RequestController.RequestResponse reply(UUID requestId, RequestController.ReplyRequest reply) {
        // 只能回答自己的请求。
        DevelopmentRequestPO request = requireOwnedRequest(requestId);
        // 只有停在等待补充时才能回答。
        if (!"WAITING_ENGINEER_REPLY".equals(request.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "当前请求不在等待补充");
        }
        // 取出当前待处理的补充提问。
        ConfirmationGatePO gate = confirmationGateMapper.selectOne(
                Wrappers.lambdaQuery(ConfirmationGatePO.class)
                        .eq(ConfirmationGatePO::getRequestId, requestId)
                        .eq(ConfirmationGatePO::getGateType, "ENGINEER_REPLY")
                        .eq(ConfirmationGatePO::getStatus, "PENDING")
        );
        // 没有待回答的提问时不能继续。
        if (gate == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "当前没有待回答的补充提问");
        }
        // 记下工程师回答，并把确认门标为已处理。
        gate.setStatus("CONFIRMED");
        gate.setEngineerId(currentEngineerId());
        gate.setComment(reply.answer());
        gate.setDecidedAt(OffsetDateTime.now());
        confirmationGateMapper.updateById(gate);
        // 回答后重新进入规划，等待负责人写出新计划。
        request.setStatus("PLANNING");
        request.setCurrentGate("NONE");
        request.setUpdatedAt(OffsetDateTime.now());
        developmentRequestMapper.updateById(request);
        // 事务提交后再重规划，避免负责人读到未提交的回答。
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                // 异步交给负责人重新规划。
                orchestrationService.replan(requestId);
            }
        });
        // 返回回答后的请求。
        return toResponse(request);
    }

    /**
     * 确认通过当前确认门。如果带了改稿正文，就按改稿确认处理。
     *
     * @param requestId 研发请求 ID
     * @param confirm   确认说明和可选改稿
     * @return 确认后的研发请求
     */
    @Transactional
    public RequestController.RequestResponse confirm(UUID requestId, RequestController.ConfirmRequest confirm) {
        // 只能确认自己的请求。
        DevelopmentRequestPO request = requireOwnedRequest(requestId);
        // 只有停在等待确认时才能确认。
        if (!"WAITING_CONFIRM".equals(request.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "当前请求不在等待确认");
        }
        // 取出当前待处理确认门。
        ConfirmationGatePO gate = pendingConfirmGate(requestId);
        // 取出待确认产物。
        ArtifactPO artifact = requireGateArtifact(gate);
        boolean edited = confirm.editedContentMd() != null && !confirm.editedContentMd().isBlank();
        // 改稿确认时，用工程师正文覆盖产物。
        if (edited) {
            artifact.setContentMd(confirm.editedContentMd());
        }
        // 产物标为已确认。
        artifact.setStatus("CONFIRMED");
        artifact.setConfirmedAt(OffsetDateTime.now());
        artifactMapper.updateById(artifact);
        // 确认门记为已确认或改稿确认。
        gate.setStatus(edited ? "EDITED_CONFIRMED" : "CONFIRMED");
        gate.setEngineerId(currentEngineerId());
        gate.setComment(confirm.comment());
        gate.setEditedContentMd(confirm.editedContentMd());
        gate.setDecidedAt(OffsetDateTime.now());
        confirmationGateMapper.updateById(gate);
        // 确认完成后离开等待确认，后续任务可以继续。本工单先回到规划完成态。
        request.setStatus("PLANNING");
        request.setCurrentGate("NONE");
        request.setUpdatedAt(OffsetDateTime.now());
        developmentRequestMapper.updateById(request);
        // 确认动作写入审计。
        auditService.append(
                request.getEngineerId(),
                request.getId(),
                edited ? AuditService.GATE_EDIT_CONFIRM : AuditService.GATE_CONFIRM,
                Map.of("gateType", gate.getGateType(), "artifactType", artifact.getArtifactType())
        );
        // 只有确认后的产物才能进入正式记忆。
        rememberConfirmedArtifact(request, artifact);
        // 事务提交后再继续实现，避免读到未提交的确认结果。
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                // 确认通过后继续改代码或结束请求。
                orchestrationService.continueAfterConfirm(requestId);
            }
        });
        // 返回确认后的请求。
        return toResponse(request);
    }

    /**
     * 列出当前工程师的正式记忆。
     *
     * @return 记忆列表
     */
    public List<MemoryController.MemoryResponse> memories() {
        // 只返回当前登录工程师自己的正式记忆。
        return memoryEntryMapper.selectList(
                        Wrappers.lambdaQuery(MemoryEntryPO.class)
                                .eq(MemoryEntryPO::getEngineerId, currentEngineerId())
                                .orderByDesc(MemoryEntryPO::getCreatedAt)
                )
                .stream()
                .map(this::toMemoryResponse)
                .toList();
    }

    /**
     * 把已确认产物写入正式记忆。草稿不会走到这里。
     *
     * @param request  研发请求
     * @param artifact 已确认产物
     */
    private void rememberConfirmedArtifact(DevelopmentRequestPO request, ArtifactPO artifact) {
        // 未确认产物不得写入正式记忆。
        if (!"CONFIRMED".equals(artifact.getStatus())) {
            return;
        }
        MemoryEntryPO memory = new MemoryEntryPO();
        memory.setId(UUID.randomUUID());
        memory.setEngineerId(request.getEngineerId());
        memory.setRequestId(request.getId());
        memory.setMemoryType("CONFIRMED_PRACTICE");
        memory.setContent(artifact.getContentMd());
        memory.setSourceArtifactId(artifact.getId());
        memory.setCreatedAt(OffsetDateTime.now());
        memoryEntryMapper.insert(memory);
    }

    /**
     * 把记忆 PO 转成接口响应。
     *
     * @param memory 正式记忆
     * @return 接口响应
     */
    private MemoryController.MemoryResponse toMemoryResponse(MemoryEntryPO memory) {
        // 响应只包含查询需要的字段。
        return new MemoryController.MemoryResponse(
                memory.getId(),
                memory.getRequestId(),
                memory.getMemoryType(),
                memory.getContent(),
                memory.getSourceArtifactId(),
                memory.getCreatedAt()
        );
    }

    /**
     * 退回当前确认门。退回产品方案时保留已确认的需求澄清。
     *
     * @param requestId 研发请求 ID
     * @param reject    退回原因
     * @return 退回后的研发请求
     */
    @Transactional
    public RequestController.RequestResponse rejectConfirm(UUID requestId, RequestController.RejectConfirmRequest reject) {
        // 只能退回自己的请求。
        DevelopmentRequestPO request = requireOwnedRequest(requestId);
        // 只有停在等待确认时才能退回。
        if (!"WAITING_CONFIRM".equals(request.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "当前请求不在等待确认");
        }
        // 取出当前待处理确认门和产物。
        ConfirmationGatePO gate = pendingConfirmGate(requestId);
        ArtifactPO artifact = requireGateArtifact(gate);
        // 只把当前待确认产物标为退回，已确认的需求澄清保持不动。
        artifact.setStatus("REJECTED");
        artifactMapper.updateById(artifact);
        // 确认门记下退回原因。
        gate.setStatus("REJECTED");
        gate.setEngineerId(currentEngineerId());
        gate.setComment(reject.comment());
        gate.setDecidedAt(OffsetDateTime.now());
        confirmationGateMapper.updateById(gate);
        // 退回后进入返工，后续只重做受影响任务。
        request.setStatus("REWORKING");
        request.setCurrentGate("NONE");
        request.setUpdatedAt(OffsetDateTime.now());
        developmentRequestMapper.updateById(request);
        // 退回动作写入审计，详情里留下原因。
        auditService.append(
                request.getEngineerId(),
                request.getId(),
                AuditService.GATE_REJECT,
                Map.of(
                        "gateType", gate.getGateType(),
                        "artifactType", artifact.getArtifactType(),
                        "comment", reject.comment()
                )
        );
        // 事务提交后再重做产品方案，避免读到未提交的退回结果。
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                // 退回后只重做受影响的产品方案，需求澄清保持已确认。
                orchestrationService.reworkAfterReject(requestId);
            }
        });
        // 返回退回后的请求。
        return toResponse(request);
    }

    /**
     * 取出当前待处理的确认门。
     *
     * @param requestId 研发请求 ID
     * @return 待处理确认门
     */
    private ConfirmationGatePO pendingConfirmGate(UUID requestId) {
        // 同一请求同时只能有一条 PENDING 确认门。
        ConfirmationGatePO gate = confirmationGateMapper.selectOne(
                Wrappers.lambdaQuery(ConfirmationGatePO.class)
                        .eq(ConfirmationGatePO::getRequestId, requestId)
                        .eq(ConfirmationGatePO::getStatus, "PENDING")
                        .ne(ConfirmationGatePO::getGateType, "ENGINEER_REPLY")
        );
        // 没有待确认事项时不能继续。
        if (gate == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "当前没有待确认事项");
        }
        return gate;
    }

    /**
     * 取出确认门指向的产物。
     *
     * @param gate 确认门
     * @return 待确认产物
     */
    private ArtifactPO requireGateArtifact(ConfirmationGatePO gate) {
        // 确认门必须指向一份产物。
        if (gate.getArtifactId() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "当前确认没有待确认产物");
        }
        ArtifactPO artifact = artifactMapper.selectById(gate.getArtifactId());
        // 产物丢失时不能确认。
        if (artifact == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "待确认产物不存在");
        }
        return artifact;
    }

    /**
     * 未结束请求或全局锁任一存在，都视为当前已有占用。
     *
     * @return 当前是否已有未结束请求
     */
    private boolean hasUnfinishedRequest() {
        // 查出任意一条尚未进入终态的研发请求。
        DevelopmentRequestPO active = developmentRequestMapper.selectOne(
                Wrappers.lambdaQuery(DevelopmentRequestPO.class)
                        .notIn(DevelopmentRequestPO::getStatus, TERMINAL_STATUSES)
        );
        // 请求占用或锁占用，任一存在都拒绝新提交。
        return active != null || activeRequestLockMapper.selectById(GLOBAL_LOCK_KEY) != null;
    }

    /**
     * 按研发请求 ID 删除全局锁。
     *
     * @param requestId 研发请求 ID
     */
    private void releaseLock(UUID requestId) {
        // 只删除这条请求占用的锁，避免误删后续请求的锁。
        activeRequestLockMapper.delete(
                Wrappers.lambdaQuery(ActiveRequestLockPO.class)
                        .eq(ActiveRequestLockPO::getRequestId, requestId)
        );
    }

    /**
     * 构造“已有未结束请求”的 409 异常。
     *
     * @return 冲突异常
     */
    private ResponseStatusException unfinishedRequestConflict() {
        // 第二条请求直接拒绝，不排队。
        return new ResponseStatusException(HttpStatus.CONFLICT, "已有未结束的研发请求，不能再提交");
    }

    /**
     * 从 Sa-Token 登录态取出当前工程师 ID。
     *
     * @return 当前工程师 ID
     */
    private UUID currentEngineerId() {
        // 登录时用工程师 ID 作为 loginId，这里按 UUID 解析回来。
        return UUID.fromString(StpUtil.getLoginIdAsString());
    }

    /**
     * 请求不存在或不属于当前工程师时，统一按不存在处理。
     *
     * @param requestId 研发请求 ID
     * @return 当前工程师拥有的研发请求
     */
    private DevelopmentRequestPO requireOwnedRequest(UUID requestId) {
        // 先按主键取出请求。
        DevelopmentRequestPO request = developmentRequestMapper.selectById(requestId);
        // 取出当前登录工程师，用来校验归属。
        UUID engineerId = currentEngineerId();
        // 请求为空或不属于当前工程师时，都按不存在处理。
        if (request == null || !engineerId.equals(request.getEngineerId())) {
            // 不区分“不存在”和“不是自己的”，避免泄露别人的请求。
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "研发请求不存在");
        }
        // 校验通过后返回该请求。
        return request;
    }

    /**
     * 把研发请求 PO 转成列表/提交/取消响应。
     *
     * @param request 研发请求
     * @return 接口响应
     */
    private RequestController.RequestResponse toResponse(DevelopmentRequestPO request) {
        // 响应只包含调用方需要的字段。
        return new RequestController.RequestResponse(
                // 请求 ID。
                request.getId(),
                // 目标仓库。
                request.getRepositoryId(),
                // 标题。
                request.getTitle(),
                // 原始说明。
                request.getRawRequest(),
                // 当前状态。
                request.getStatus()
        );
    }

    /**
     * 把审计 PO 转成接口响应。
     *
     * @param log 审计记录
     * @return 接口响应
     */
    private AuditController.AuditLogResponse toAuditResponse(AuditLogPO log) {
        // 响应只包含查询需要的字段。
        return new AuditController.AuditLogResponse(
                // 审计主键。
                log.getId(),
                // 操作人。
                log.getEngineerId(),
                // 相关研发请求。
                log.getRequestId(),
                // 动作名。
                log.getAction(),
                // 动作详情。
                log.getDetailJson(),
                // 记录时间。
                log.getCreatedAt()
        );
    }

    /**
     * 把分派任务 PO 转成接口响应。
     *
     * @param task 分派任务
     * @return 接口响应
     */
    private PlanController.TaskResponse toTaskResponse(PlannedTaskPO task) {
        // 响应只包含查询需要的字段。
        return new PlanController.TaskResponse(
                // 任务主键。
                task.getId(),
                // 角色。
                task.getRole(),
                // 标题。
                task.getTitle(),
                // 分派说明。
                task.getInstruction(),
                // 任务状态。
                task.getStatus(),
                // 顺序。
                task.getSortNo()
        );
    }

    /**
     * 把产物 PO 转成接口响应。
     *
     * @param artifact 产物
     * @return 接口响应
     */
    private ArtifactController.ArtifactResponse toArtifactResponse(ArtifactPO artifact) {
        // 响应只包含查询需要的字段。
        return new ArtifactController.ArtifactResponse(
                // 产物主键。
                artifact.getId(),
                // 产物类型。
                artifact.getArtifactType(),
                // 版本号。
                artifact.getVersionNo(),
                // 产物状态。
                artifact.getStatus(),
                // 标题。
                artifact.getTitle(),
                // Markdown 正文。
                artifact.getContentMd(),
                // 创建时间。
                artifact.getCreatedAt()
        );
    }
}
