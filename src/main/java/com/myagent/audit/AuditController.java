package com.myagent.audit;

import com.myagent.request.RequestAppService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 研发请求的审计查询。
 */
@RestController
@RequestMapping("/api/v1/requests")
public class AuditController {

    /** 研发请求应用服务，负责校验请求归属并查出审计。 */
    private final RequestAppService requestAppService;

    /**
     * 注入研发请求应用服务。
     *
     * @param requestAppService 研发请求应用服务
     */
    public AuditController(RequestAppService requestAppService) {
        // 保存请求服务，查询前先确认请求属于当前工程师。
        this.requestAppService = requestAppService;
    }

    /**
     * 返回指定研发请求的审计记录，时间从早到晚。
     *
     * @param id 研发请求 ID
     * @return 审计列表
     */
    @GetMapping("/{id}/audit")
    public List<AuditLogResponse> list(@PathVariable UUID id) {
        // 查询交给应用服务，控制器只负责转发。
        return requestAppService.auditLogs(id);
    }

    /**
     * 审计列表项。
     *
     * @param id         审计主键
     * @param engineerId 操作人
     * @param requestId  相关研发请求
     * @param action     动作名
     * @param detailJson 动作详情 JSON
     * @param createdAt  记录时间
     */
    public record AuditLogResponse(
            UUID id,
            UUID engineerId,
            UUID requestId,
            String action,
            String detailJson,
            OffsetDateTime createdAt
    ) {
    }
}
