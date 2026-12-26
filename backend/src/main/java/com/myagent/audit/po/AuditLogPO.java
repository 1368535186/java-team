package com.myagent.audit.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.myagent.persistence.JsonbTypeHandler;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * 关键操作审计，对应表 {@code audit_log}。
 * 只追加，不改写。
 */
@TableName(value = "audit_log", autoResultMap = true)
public class AuditLogPO {

    /** 审计主键。插入时由应用写入 UUID。 */
    @TableId(type = IdType.INPUT)
    private UUID id;
    /** 操作人，逻辑关联 engineer_account.id，可空。 */
    private UUID engineerId;
    /** 相关研发请求，逻辑关联 development_request.id，可空。 */
    private UUID requestId;
    /** 动作名，例如 REQUEST_SUBMIT、REQUEST_CANCEL。 */
    private String action;
    /** 动作详情 JSON 文本，对应库字段 detail_json。 */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String detailJson;
    /** 记录时间。 */
    private OffsetDateTime createdAt;

    /** 读取审计主键。 */
    public UUID getId() {
        // 返回审计主键。
        return id;
    }

    /** 设置审计主键。 */
    public void setId(UUID id) {
        // 写入审计主键。
        this.id = id;
    }

    /** 读取操作人。 */
    public UUID getEngineerId() {
        // 返回操作人 ID。
        return engineerId;
    }

    /** 设置操作人。 */
    public void setEngineerId(UUID engineerId) {
        // 写入操作人 ID。
        this.engineerId = engineerId;
    }

    /** 读取相关研发请求。 */
    public UUID getRequestId() {
        // 返回相关研发请求 ID。
        return requestId;
    }

    /** 设置相关研发请求。 */
    public void setRequestId(UUID requestId) {
        // 写入相关研发请求 ID。
        this.requestId = requestId;
    }

    /** 读取动作名。 */
    public String getAction() {
        // 返回动作名。
        return action;
    }

    /** 设置动作名。 */
    public void setAction(String action) {
        // 写入动作名。
        this.action = action;
    }

    /** 读取动作详情。 */
    public String getDetailJson() {
        // 返回动作详情 JSON。
        return detailJson;
    }

    /** 设置动作详情。 */
    public void setDetailJson(String detailJson) {
        // 写入动作详情 JSON。
        this.detailJson = detailJson;
    }

    /** 读取记录时间。 */
    public OffsetDateTime getCreatedAt() {
        // 返回记录时间。
        return createdAt;
    }

    /** 设置记录时间。 */
    public void setCreatedAt(OffsetDateTime createdAt) {
        // 写入记录时间。
        this.createdAt = createdAt;
    }
}
