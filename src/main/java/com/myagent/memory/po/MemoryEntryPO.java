package com.myagent.memory.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * 正式记忆，对应表 {@code memory_entry}。
 * 只收已确认内容。
 */
@TableName("memory_entry")
public class MemoryEntryPO {

    /** 记忆主键。 */
    @TableId(type = IdType.INPUT)
    private UUID id;
    /** 所属工程师。 */
    private UUID engineerId;
    /** 来源请求，可空。 */
    private UUID requestId;
    /** PREFERENCE / CONFIRMED_PRACTICE / REQUEST_OUTCOME。 */
    private String memoryType;
    /** 记忆正文。 */
    private String content;
    /** 来源产物，可空。 */
    private UUID sourceArtifactId;
    /** 创建时间。 */
    private OffsetDateTime createdAt;

    /** 读取记忆主键。 */
    public UUID getId() {
        // 返回记忆主键。
        return id;
    }

    /** 设置记忆主键。 */
    public void setId(UUID id) {
        // 写入记忆主键。
        this.id = id;
    }

    /** 读取所属工程师。 */
    public UUID getEngineerId() {
        // 返回所属工程师 ID。
        return engineerId;
    }

    /** 设置所属工程师。 */
    public void setEngineerId(UUID engineerId) {
        // 写入所属工程师 ID。
        this.engineerId = engineerId;
    }

    /** 读取来源请求。 */
    public UUID getRequestId() {
        // 返回来源请求 ID。
        return requestId;
    }

    /** 设置来源请求。 */
    public void setRequestId(UUID requestId) {
        // 写入来源请求 ID。
        this.requestId = requestId;
    }

    /** 读取记忆类型。 */
    public String getMemoryType() {
        // 返回记忆类型。
        return memoryType;
    }

    /** 设置记忆类型。 */
    public void setMemoryType(String memoryType) {
        // 写入记忆类型。
        this.memoryType = memoryType;
    }

    /** 读取记忆正文。 */
    public String getContent() {
        // 返回记忆正文。
        return content;
    }

    /** 设置记忆正文。 */
    public void setContent(String content) {
        // 写入记忆正文。
        this.content = content;
    }

    /** 读取来源产物。 */
    public UUID getSourceArtifactId() {
        // 返回来源产物 ID。
        return sourceArtifactId;
    }

    /** 设置来源产物。 */
    public void setSourceArtifactId(UUID sourceArtifactId) {
        // 写入来源产物 ID。
        this.sourceArtifactId = sourceArtifactId;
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
}
