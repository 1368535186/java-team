package com.myagent.plan.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * 负责人计划，对应表 {@code lead_plan}。
 * 每次重规划新增一版，不覆盖旧计划。
 */
@TableName("lead_plan")
public class LeadPlanPO {

    /** 计划主键。 */
    @TableId(type = IdType.INPUT)
    private UUID id;
    /** 所属研发请求。 */
    private UUID requestId;
    /** 同一请求内从 1 递增的计划版本。 */
    private Integer versionNo;
    /** DIRECT_ANSWER 直接回答 / TASK_PLAN 分派任务。 */
    private String mode;
    /** 计划说明。 */
    private String summary;
    /** 本次是否改代码。 */
    private Boolean needsCodeChange;
    /** 负责人是否计划在必要时发起确认。 */
    private Boolean confirmWhenNeeded;
    /** DRAFT / ACTIVE / SUPERSEDED。 */
    private String status;
    /** 创建时间。 */
    private OffsetDateTime createdAt;

    /** 读取计划主键。 */
    public UUID getId() {
        // 返回计划主键。
        return id;
    }

    /** 设置计划主键。 */
    public void setId(UUID id) {
        // 写入计划主键。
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

    /** 读取计划版本号。 */
    public Integer getVersionNo() {
        // 返回计划版本号。
        return versionNo;
    }

    /** 设置计划版本号。 */
    public void setVersionNo(Integer versionNo) {
        // 写入计划版本号。
        this.versionNo = versionNo;
    }

    /** 读取计划模式。 */
    public String getMode() {
        // 返回计划模式。
        return mode;
    }

    /** 设置计划模式。 */
    public void setMode(String mode) {
        // 写入计划模式。
        this.mode = mode;
    }

    /** 读取计划说明。 */
    public String getSummary() {
        // 返回计划说明。
        return summary;
    }

    /** 设置计划说明。 */
    public void setSummary(String summary) {
        // 写入计划说明。
        this.summary = summary;
    }

    /** 读取是否改代码。 */
    public Boolean getNeedsCodeChange() {
        // 返回是否改代码。
        return needsCodeChange;
    }

    /** 设置是否改代码。 */
    public void setNeedsCodeChange(Boolean needsCodeChange) {
        // 写入是否改代码。
        this.needsCodeChange = needsCodeChange;
    }

    /** 读取是否计划发起确认。 */
    public Boolean getConfirmWhenNeeded() {
        // 返回是否计划发起确认。
        return confirmWhenNeeded;
    }

    /** 设置是否计划发起确认。 */
    public void setConfirmWhenNeeded(Boolean confirmWhenNeeded) {
        // 写入是否计划发起确认。
        this.confirmWhenNeeded = confirmWhenNeeded;
    }

    /** 读取计划状态。 */
    public String getStatus() {
        // 返回计划状态。
        return status;
    }

    /** 设置计划状态。 */
    public void setStatus(String status) {
        // 写入计划状态。
        this.status = status;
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
