package com.myagent.artifact.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.myagent.persistence.JsonbTypeHandler;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * 协作产物，对应表 {@code artifact}。
 * 同类产物可有多版本。
 */
@TableName(value = "artifact", autoResultMap = true)
public class ArtifactPO {

    /** 产物主键。 */
    @TableId(type = IdType.INPUT)
    private UUID id;
    /** 所属研发请求。 */
    private UUID requestId;
    /** 产出该产物的执行记录，可空。 */
    private UUID runId;
    /** 产物类型，例如 DIRECT_ANSWER。 */
    private String artifactType;
    /** 同一请求同一类型下的版本号。 */
    private Integer versionNo;
    /** DRAFT / CONFIRMED / SUPERSEDED / REJECTED。 */
    private String status;
    /** 产物标题。 */
    private String title;
    /** Markdown 正文。 */
    private String contentMd;
    /** 结构化字段 JSON，可空。 */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String extraJson;
    /** 创建时间。 */
    private OffsetDateTime createdAt;
    /** 确认时间，可空。 */
    private OffsetDateTime confirmedAt;

    /** 读取产物主键。 */
    public UUID getId() {
        // 返回产物主键。
        return id;
    }

    /** 设置产物主键。 */
    public void setId(UUID id) {
        // 写入产物主键。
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

    /** 读取执行记录 ID。 */
    public UUID getRunId() {
        // 返回执行记录 ID。
        return runId;
    }

    /** 设置执行记录 ID。 */
    public void setRunId(UUID runId) {
        // 写入执行记录 ID。
        this.runId = runId;
    }

    /** 读取产物类型。 */
    public String getArtifactType() {
        // 返回产物类型。
        return artifactType;
    }

    /** 设置产物类型。 */
    public void setArtifactType(String artifactType) {
        // 写入产物类型。
        this.artifactType = artifactType;
    }

    /** 读取版本号。 */
    public Integer getVersionNo() {
        // 返回版本号。
        return versionNo;
    }

    /** 设置版本号。 */
    public void setVersionNo(Integer versionNo) {
        // 写入版本号。
        this.versionNo = versionNo;
    }

    /** 读取产物状态。 */
    public String getStatus() {
        // 返回产物状态。
        return status;
    }

    /** 设置产物状态。 */
    public void setStatus(String status) {
        // 写入产物状态。
        this.status = status;
    }

    /** 读取标题。 */
    public String getTitle() {
        // 返回产物标题。
        return title;
    }

    /** 设置标题。 */
    public void setTitle(String title) {
        // 写入产物标题。
        this.title = title;
    }

    /** 读取 Markdown 正文。 */
    public String getContentMd() {
        // 返回 Markdown 正文。
        return contentMd;
    }

    /** 设置 Markdown 正文。 */
    public void setContentMd(String contentMd) {
        // 写入 Markdown 正文。
        this.contentMd = contentMd;
    }

    /** 读取结构化字段。 */
    public String getExtraJson() {
        // 返回结构化字段 JSON。
        return extraJson;
    }

    /** 设置结构化字段。 */
    public void setExtraJson(String extraJson) {
        // 写入结构化字段 JSON。
        this.extraJson = extraJson;
    }

    /** 读取创建时间。 */
    public OffsetDateTime getCreatedAt() {
        // 返回创建时间。
        return createdAt;
    }

    /** 设置创建时间。 */
    public void setCreatedAt(OffsetDateTime createdAt) {
        // 写入创建时间。
        this.createdAt = createdAt;
    }

    /** 读取确认时间。 */
    public OffsetDateTime getConfirmedAt() {
        // 返回确认时间。
        return confirmedAt;
    }

    /** 设置确认时间。 */
    public void setConfirmedAt(OffsetDateTime confirmedAt) {
        // 写入确认时间。
        this.confirmedAt = confirmedAt;
    }
}
