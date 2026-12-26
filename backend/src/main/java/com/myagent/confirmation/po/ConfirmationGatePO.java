package com.myagent.confirmation.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * 负责人发起的人工确认，对应表 {@code confirmation_gate}。
 * 补充提问也落在这张表，类型为 ENGINEER_REPLY。
 */
@TableName("confirmation_gate")
public class ConfirmationGatePO {

    /** 确认门主键。 */
    @TableId(type = IdType.INPUT)
    private UUID id;
    /** 所属研发请求。 */
    private UUID requestId;
    /** PLAN / CHANGE / DECISION / ENGINEER_REPLY。 */
    private String gateType;
    /** 负责人为何此时需要确认或补充。 */
    private String reason;
    /** 待确认产物，补充提问时可空。 */
    private UUID artifactId;
    /** PENDING / CONFIRMED / REJECTED / EDITED_CONFIRMED。 */
    private String status;
    /** 处理人，处理后写入。 */
    private UUID engineerId;
    /** 退回原因、备注或工程师补充回答。 */
    private String comment;
    /** 工程师直接改稿后的正文。 */
    private String editedContentMd;
    /** 发起时间。 */
    private OffsetDateTime createdAt;
    /** 处理时间。 */
    private OffsetDateTime decidedAt;

    /** 读取确认门主键。 */
    public UUID getId() {
        // 返回确认门主键。
        return id;
    }

    /** 设置确认门主键。 */
    public void setId(UUID id) {
        // 写入确认门主键。
        this.id = id;
    }

    /** 读取所属研发请求。 */
    public UUID getRequestId() {
        // 返回所属研发请求 ID。
        return requestId;
    }

    /** 设置所属研发请求。 */
    public void setRequestId(UUID requestId) {
        // 写入所属研发请求 ID。
        this.requestId = requestId;
    }

    /** 读取确认门类型。 */
    public String getGateType() {
        // 返回确认门类型。
        return gateType;
    }

    /** 设置确认门类型。 */
    public void setGateType(String gateType) {
        // 写入确认门类型。
        this.gateType = gateType;
    }

    /** 读取发起原因。 */
    public String getReason() {
        // 返回发起原因。
        return reason;
    }

    /** 设置发起原因。 */
    public void setReason(String reason) {
        // 写入发起原因。
        this.reason = reason;
    }

    /** 读取待确认产物。 */
    public UUID getArtifactId() {
        // 返回待确认产物 ID。
        return artifactId;
    }

    /** 设置待确认产物。 */
    public void setArtifactId(UUID artifactId) {
        // 写入待确认产物 ID。
        this.artifactId = artifactId;
    }

    /** 读取确认门状态。 */
    public String getStatus() {
        // 返回确认门状态。
        return status;
    }

    /** 设置确认门状态。 */
    public void setStatus(String status) {
        // 写入确认门状态。
        this.status = status;
    }

    /** 读取处理人。 */
    public UUID getEngineerId() {
        // 返回处理人 ID。
        return engineerId;
    }

    /** 设置处理人。 */
    public void setEngineerId(UUID engineerId) {
        // 写入处理人 ID。
        this.engineerId = engineerId;
    }

    /** 读取备注或补充回答。 */
    public String getComment() {
        // 返回备注或补充回答。
        return comment;
    }

    /** 设置备注或补充回答。 */
    public void setComment(String comment) {
        // 写入备注或补充回答。
        this.comment = comment;
    }

    /** 读取改稿正文。 */
    public String getEditedContentMd() {
        // 返回改稿正文。
        return editedContentMd;
    }

    /** 设置改稿正文。 */
    public void setEditedContentMd(String editedContentMd) {
        // 写入改稿正文。
        this.editedContentMd = editedContentMd;
    }

    /** 读取发起时间。 */
    public OffsetDateTime getCreatedAt() {
        // 返回发起时间。
        return createdAt;
    }

    /** 设置发起时间。 */
    public void setCreatedAt(OffsetDateTime createdAt) {
        // 写入发起时间。
        this.createdAt = createdAt;
    }

    /** 读取处理时间。 */
    public OffsetDateTime getDecidedAt() {
        // 返回处理时间。
        return decidedAt;
    }

    /** 设置处理时间。 */
    public void setDecidedAt(OffsetDateTime decidedAt) {
        // 写入处理时间。
        this.decidedAt = decidedAt;
    }
}
