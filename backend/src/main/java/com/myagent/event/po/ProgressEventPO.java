package com.myagent.event.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * 请求进度事件，对应表 {@code progress_event}。
 */
@TableName("progress_event")
public class ProgressEventPO {

    /** 事件主键。 */
    @TableId(type = IdType.INPUT)
    private UUID id;
    /** 所属研发请求。 */
    private UUID requestId;
    /** 事件类型。 */
    private String eventType;
    /** 事件内容。 */
    private String payload;
    /** 创建时间。 */
    private OffsetDateTime createdAt;

    /** 读取事件主键。 */
    public UUID getId() {
        // 返回事件主键。
        return id;
    }

    /** 设置事件主键。 */
    public void setId(UUID id) {
        // 写入事件主键。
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

    /** 读取事件类型。 */
    public String getEventType() {
        // 返回事件类型。
        return eventType;
    }

    /** 设置事件类型。 */
    public void setEventType(String eventType) {
        // 写入事件类型。
        this.eventType = eventType;
    }

    /** 读取事件内容。 */
    public String getPayload() {
        // 返回事件内容。
        return payload;
    }

    /** 设置事件内容。 */
    public void setPayload(String payload) {
        // 写入事件内容。
        this.payload = payload;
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
