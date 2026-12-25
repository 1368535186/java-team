package com.myagent.request.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * 研发请求，对应表 {@code development_request}。
 * 一条记录表示研发工程师提交的一次研发工作。
 */
@TableName("development_request")
public class DevelopmentRequestPO {

    /** 研发请求主键。 */
    @TableId(type = IdType.INPUT)
    private UUID id;
    /** 提交该请求的研发工程师，指向 engineer_account.id。 */
    private UUID engineerId;
    /** 目标仓库，指向 repository_binding.id。 */
    private UUID repositoryId;
    /** 请求标题。 */
    private String title;
    /** 工程师提交的原始说明。 */
    private String rawRequest;
    /**
     * 请求状态。提交后为 SUBMITTED；
     * 终态为 COMPLETED、REJECTED、FAILED、CANCELLED。
     */
    private String status;
    /** 负责人计划模式。规划前为 UNDECIDED。 */
    private String planMode;
    /** 当前确认门。无确认时为 NONE。 */
    private String currentGate;
    /** 改代码时的工作分支，未改代码时为空。 */
    private String workBranch;
    /** 工作区路径，未创建 worktree 时为空。 */
    private String worktreePath;
    /** 工作分支起点提交。 */
    private String baseCommit;
    /** 工作分支当前提交。 */
    private String headCommit;
    /** 失败原因，未失败时为空。 */
    private String failureReason;
    /** 创建时间。 */
    private OffsetDateTime createdAt;
    /** 最近更新时间，由表触发器维护。 */
    private OffsetDateTime updatedAt;
    /** 进入终态的时间，未结束时为空。 */
    private OffsetDateTime finishedAt;

    /** 读取研发请求主键。 */
    public UUID getId() {
        // 返回研发请求主键。
        return id;
    }

    /** 设置研发请求主键。 */
    public void setId(UUID id) {
        // 写入研发请求主键。
        this.id = id;
    }

    /** 读取提交人工程师 ID。 */
    public UUID getEngineerId() {
        // 返回提交人工程师 ID。
        return engineerId;
    }

    /** 设置提交人工程师 ID。 */
    public void setEngineerId(UUID engineerId) {
        // 写入提交人工程师 ID。
        this.engineerId = engineerId;
    }

    /** 读取目标仓库 ID。 */
    public UUID getRepositoryId() {
        // 返回目标仓库 ID。
        return repositoryId;
    }

    /** 设置目标仓库 ID。 */
    public void setRepositoryId(UUID repositoryId) {
        // 写入目标仓库 ID。
        this.repositoryId = repositoryId;
    }

    /** 读取标题。 */
    public String getTitle() {
        // 返回请求标题。
        return title;
    }

    /** 设置标题。 */
    public void setTitle(String title) {
        // 写入请求标题。
        this.title = title;
    }

    /** 读取原始说明。 */
    public String getRawRequest() {
        // 返回工程师提交的原始说明。
        return rawRequest;
    }

    /** 设置原始说明。 */
    public void setRawRequest(String rawRequest) {
        // 写入原始说明。
        this.rawRequest = rawRequest;
    }

    /** 读取请求状态。 */
    public String getStatus() {
        // 返回当前请求状态。
        return status;
    }

    /** 设置请求状态。 */
    public void setStatus(String status) {
        // 写入请求状态。
        this.status = status;
    }

    /** 读取计划模式。 */
    public String getPlanMode() {
        // 返回负责人计划模式。
        return planMode;
    }

    /** 设置计划模式。 */
    public void setPlanMode(String planMode) {
        // 写入计划模式。
        this.planMode = planMode;
    }

    /** 读取当前确认门。 */
    public String getCurrentGate() {
        // 返回当前确认门。
        return currentGate;
    }

    /** 设置当前确认门。 */
    public void setCurrentGate(String currentGate) {
        // 写入当前确认门。
        this.currentGate = currentGate;
    }

    /** 读取工作分支。 */
    public String getWorkBranch() {
        // 返回工作分支，未改代码时为空。
        return workBranch;
    }

    /** 设置工作分支。 */
    public void setWorkBranch(String workBranch) {
        // 写入工作分支。
        this.workBranch = workBranch;
    }

    /** 读取工作区路径。 */
    public String getWorktreePath() {
        // 返回工作区路径。
        return worktreePath;
    }

    /** 设置工作区路径。 */
    public void setWorktreePath(String worktreePath) {
        // 写入工作区路径。
        this.worktreePath = worktreePath;
    }

    /** 读取起点提交。 */
    public String getBaseCommit() {
        // 返回工作分支起点提交。
        return baseCommit;
    }

    /** 设置起点提交。 */
    public void setBaseCommit(String baseCommit) {
        // 写入起点提交。
        this.baseCommit = baseCommit;
    }

    /** 读取当前提交。 */
    public String getHeadCommit() {
        // 返回工作分支当前提交。
        return headCommit;
    }

    /** 设置当前提交。 */
    public void setHeadCommit(String headCommit) {
        // 写入当前提交。
        this.headCommit = headCommit;
    }

    /** 读取失败原因。 */
    public String getFailureReason() {
        // 返回失败原因，未失败时为空。
        return failureReason;
    }

    /** 设置失败原因。 */
    public void setFailureReason(String failureReason) {
        // 写入失败原因。
        this.failureReason = failureReason;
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

    /** 读取结束时间。 */
    public OffsetDateTime getFinishedAt() {
        // 返回进入终态的时间，未结束时为空。
        return finishedAt;
    }

    /** 设置结束时间。 */
    public void setFinishedAt(OffsetDateTime finishedAt) {
        // 写入结束时间。
        this.finishedAt = finishedAt;
    }
}
