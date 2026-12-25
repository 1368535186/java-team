package com.myagent.plan.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * 负责人分派出的任务，对应表 {@code planned_task}。
 * 一次请求可以只包含部分角色。
 */
@TableName("planned_task")
public class PlannedTaskPO {

    /** 任务主键。 */
    @TableId(type = IdType.INPUT)
    private UUID id;
    /** 所属研发请求。 */
    private UUID requestId;
    /** 所属计划版本。 */
    private UUID planId;
    /** 角色：REQUIREMENT / PRODUCT / BACKEND / FRONTEND / TEST。 */
    private String role;
    /** 任务标题。 */
    private String title;
    /** 分派说明。 */
    private String instruction;
    /** 前置任务，可空。 */
    private UUID dependsOnTaskId;
    /** PENDING / RUNNING / SUCCEEDED / FAILED / SKIPPED / CANCELLED。 */
    private String status;
    /** 同一计划内的展示和执行顺序。 */
    private Integer sortNo;
    /** 创建时间。 */
    private OffsetDateTime createdAt;
    /** 最近更新时间。 */
    private OffsetDateTime updatedAt;

    /** 读取任务主键。 */
    public UUID getId() {
        // 返回任务主键。
        return id;
    }

    /** 设置任务主键。 */
    public void setId(UUID id) {
        // 写入任务主键。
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

    /** 读取所属计划。 */
    public UUID getPlanId() {
        // 返回所属计划 ID。
        return planId;
    }

    /** 设置所属计划。 */
    public void setPlanId(UUID planId) {
        // 写入所属计划 ID。
        this.planId = planId;
    }

    /** 读取角色。 */
    public String getRole() {
        // 返回角色。
        return role;
    }

    /** 设置角色。 */
    public void setRole(String role) {
        // 写入角色。
        this.role = role;
    }

    /** 读取任务标题。 */
    public String getTitle() {
        // 返回任务标题。
        return title;
    }

    /** 设置任务标题。 */
    public void setTitle(String title) {
        // 写入任务标题。
        this.title = title;
    }

    /** 读取分派说明。 */
    public String getInstruction() {
        // 返回分派说明。
        return instruction;
    }

    /** 设置分派说明。 */
    public void setInstruction(String instruction) {
        // 写入分派说明。
        this.instruction = instruction;
    }

    /** 读取前置任务。 */
    public UUID getDependsOnTaskId() {
        // 返回前置任务 ID。
        return dependsOnTaskId;
    }

    /** 设置前置任务。 */
    public void setDependsOnTaskId(UUID dependsOnTaskId) {
        // 写入前置任务 ID。
        this.dependsOnTaskId = dependsOnTaskId;
    }

    /** 读取任务状态。 */
    public String getStatus() {
        // 返回任务状态。
        return status;
    }

    /** 设置任务状态。 */
    public void setStatus(String status) {
        // 写入任务状态。
        this.status = status;
    }

    /** 读取排序号。 */
    public Integer getSortNo() {
        // 返回排序号。
        return sortNo;
    }

    /** 设置排序号。 */
    public void setSortNo(Integer sortNo) {
        // 写入排序号。
        this.sortNo = sortNo;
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

    /** 读取最近更新时间。 */
    public OffsetDateTime getUpdatedAt() {
        // 返回最近更新时间。
        return updatedAt;
    }

    /** 设置最近更新时间。 */
    public void setUpdatedAt(OffsetDateTime updatedAt) {
        // 写入最近更新时间。
        this.updatedAt = updatedAt;
    }
}
