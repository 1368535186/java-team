package com.myagent.request;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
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
import org.springframework.web.server.ResponseStatusException;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class RequestAppService {

    private static final String GLOBAL_LOCK_KEY = "GLOBAL";
    private static final Set<String> TERMINAL_STATUSES = Set.of("COMPLETED", "REJECTED", "FAILED", "CANCELLED");

    private final DevelopmentRequestMapper developmentRequestMapper;
    private final ActiveRequestLockMapper activeRequestLockMapper;
    private final RepositoryBindingMapper repositoryBindingMapper;

    public RequestAppService(
            DevelopmentRequestMapper developmentRequestMapper,
            ActiveRequestLockMapper activeRequestLockMapper,
            RepositoryBindingMapper repositoryBindingMapper
    ) {
        this.developmentRequestMapper = developmentRequestMapper;
        this.activeRequestLockMapper = activeRequestLockMapper;
        this.repositoryBindingMapper = repositoryBindingMapper;
    }

    @Transactional
    public RequestController.RequestResponse submit(RequestController.SubmitRequest request) {
        RepositoryBindingPO repository = repositoryBindingMapper.selectById(request.repositoryId());
        if (repository == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "可协作仓库不存在");
        }
        if (hasUnfinishedRequest()) {
            throw unfinishedRequestConflict();
        }
        DevelopmentRequestPO created = new DevelopmentRequestPO();
        created.setId(UUID.randomUUID());
        created.setEngineerId(currentEngineerId());
        created.setRepositoryId(request.repositoryId());
        created.setTitle(request.title());
        created.setRawRequest(request.rawRequest());
        created.setStatus("SUBMITTED");
        created.setPlanMode("UNDECIDED");
        created.setCurrentGate("NONE");
        try {
            developmentRequestMapper.insert(created);
            ActiveRequestLockPO lock = new ActiveRequestLockPO();
            lock.setLockKey(GLOBAL_LOCK_KEY);
            lock.setRequestId(created.getId());
            activeRequestLockMapper.insert(lock);
        } catch (DataIntegrityViolationException ex) {
            throw unfinishedRequestConflict();
        }
        return toResponse(created);
    }

    public List<RequestController.RequestResponse> list() {
        UUID engineerId = currentEngineerId();
        return developmentRequestMapper.selectList(
                        Wrappers.lambdaQuery(DevelopmentRequestPO.class)
                                .eq(DevelopmentRequestPO::getEngineerId, engineerId)
                                .orderByDesc(DevelopmentRequestPO::getCreatedAt)
                )
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public RequestController.RequestDetailResponse detail(UUID requestId) {
        DevelopmentRequestPO request = requireOwnedRequest(requestId);
        return new RequestController.RequestDetailResponse(
                request.getId(),
                request.getRepositoryId(),
                request.getTitle(),
                request.getRawRequest(),
                request.getStatus(),
                availableActions(request.getStatus())
        );
    }

    private List<String> availableActions(String status) {
        if (TERMINAL_STATUSES.contains(status)) {
            return List.of();
        }
        return List.of("CANCEL");
    }

    @Transactional
    public RequestController.RequestResponse cancel(UUID requestId) {
        DevelopmentRequestPO request = requireOwnedRequest(requestId);
        if (TERMINAL_STATUSES.contains(request.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "研发请求已结束，不能取消");
        }
        request.setStatus("CANCELLED");
        request.setFinishedAt(OffsetDateTime.now());
        request.setUpdatedAt(OffsetDateTime.now());
        developmentRequestMapper.updateById(request);
        releaseLock(requestId);
        return toResponse(request);
    }

    private boolean hasUnfinishedRequest() {
        DevelopmentRequestPO active = developmentRequestMapper.selectOne(
                Wrappers.lambdaQuery(DevelopmentRequestPO.class)
                        .notIn(DevelopmentRequestPO::getStatus, TERMINAL_STATUSES)
        );
        return active != null || activeRequestLockMapper.selectById(GLOBAL_LOCK_KEY) != null;
    }

    private void releaseLock(UUID requestId) {
        activeRequestLockMapper.delete(
                Wrappers.lambdaQuery(ActiveRequestLockPO.class)
                        .eq(ActiveRequestLockPO::getRequestId, requestId)
        );
    }

    private ResponseStatusException unfinishedRequestConflict() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "已有未结束的研发请求，不能再提交");
    }

    private UUID currentEngineerId() {
        return UUID.fromString(StpUtil.getLoginIdAsString());
    }

    private DevelopmentRequestPO requireOwnedRequest(UUID requestId) {
        DevelopmentRequestPO request = developmentRequestMapper.selectById(requestId);
        UUID engineerId = currentEngineerId();
        if (request == null || !engineerId.equals(request.getEngineerId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "研发请求不存在");
        }
        return request;
    }

    private RequestController.RequestResponse toResponse(DevelopmentRequestPO request) {
        return new RequestController.RequestResponse(
                request.getId(),
                request.getRepositoryId(),
                request.getTitle(),
                request.getRawRequest(),
                request.getStatus()
        );
    }
}
