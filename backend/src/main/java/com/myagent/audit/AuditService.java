package com.myagent.audit;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.myagent.audit.mapper.AuditLogMapper;
import com.myagent.audit.po.AuditLogPO;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 关键操作审计。只追加写入，并按研发请求查出记录。
 */
@Service
public class AuditService {

    /** 提交研发请求。 */
    public static final String REQUEST_SUBMIT = "REQUEST_SUBMIT";
    /** 取消研发请求。 */
    public static final String REQUEST_CANCEL = "REQUEST_CANCEL";
    /** 确认通过。 */
    public static final String GATE_CONFIRM = "GATE_CONFIRM";
    /** 退回确认。 */
    public static final String GATE_REJECT = "GATE_REJECT";
    /** 改稿后确认。 */
    public static final String GATE_EDIT_CONFIRM = "GATE_EDIT_CONFIRM";

    /** 审计日志表访问。 */
    private final AuditLogMapper auditLogMapper;
    /** 把动作详情编成 JSON 文本。 */
    private final ObjectMapper objectMapper;

    /**
     * 注入审计 Mapper 和 JSON 编码器。
     *
     * @param auditLogMapper 审计日志表访问
     * @param objectMapper   JSON 编码器
     */
    public AuditService(AuditLogMapper auditLogMapper, ObjectMapper objectMapper) {
        // 保存审计表访问。
        this.auditLogMapper = auditLogMapper;
        // 保存 JSON 编码器，写入 detail_json。
        this.objectMapper = objectMapper;
    }

    /**
     * 追加一条审计记录。
     *
     * @param engineerId 操作人
     * @param requestId  相关研发请求
     * @param action     动作名
     * @param detail     动作详情
     */
    public void append(UUID engineerId, UUID requestId, String action, Map<String, Object> detail) {
        // 组装只追加的审计行。
        AuditLogPO log = new AuditLogPO();
        // 应用侧生成审计主键。
        log.setId(UUID.randomUUID());
        // 记录操作人。
        log.setEngineerId(engineerId);
        // 记录相关研发请求。
        log.setRequestId(requestId);
        // 记录动作名。
        log.setAction(action);
        // 把详情编成 JSON 后入库。
        log.setDetailJson(toJson(detail));
        // 记录写入时间。
        log.setCreatedAt(OffsetDateTime.now());
        // 插入审计表，不更新旧记录。
        auditLogMapper.insert(log);
    }

    /**
     * 按研发请求查出审计记录，时间从早到晚。
     *
     * @param requestId 研发请求 ID
     * @return 审计记录
     */
    public List<AuditLogPO> listByRequestId(UUID requestId) {
        // 只查这一条请求的审计，按时间顺序返回。
        return auditLogMapper.selectList(
                Wrappers.lambdaQuery(AuditLogPO.class)
                        .eq(AuditLogPO::getRequestId, requestId)
                        .orderByAsc(AuditLogPO::getCreatedAt)
        );
    }

    /**
     * 把动作详情编成 JSON 文本。
     *
     * @param detail 动作详情
     * @return JSON 文本；空详情返回 null
     */
    private String toJson(Map<String, Object> detail) {
        // 没有详情时不写 jsonb。
        if (detail == null || detail.isEmpty()) {
            return null;
        }
        try {
            // 编码失败视为编程错误，避免写入半截 JSON。
            return objectMapper.writeValueAsString(detail);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("审计详情无法编码为 JSON", ex);
        }
    }
}
