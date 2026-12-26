package com.myagent.workspace.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * 工作区快照，对应表 {@code workspace_snapshot}。
 * 只在真正改代码时出现。
 */
@TableName("workspace_snapshot")
public class WorkspaceSnapshotPO {

    /** 快照主键。 */
    @TableId(type = IdType.INPUT)
    private UUID id;
    /** 所属研发请求。 */
    private UUID requestId;
    /** worktree 路径。 */
    private String worktreePath;
    /** 工作分支名。 */
    private String workBranch;
    /** 起始提交。 */
    private String baseCommit;
    /** 当前最新提交。 */
    private String headCommit;
    /** 提交说明。 */
    private String commitMessage;
    /** 是否已推远程。 */
    private Boolean pushed;
    /** 可选 PR 地址。 */
    private String pullRequestUrl;
    /** 创建时间。 */
    private OffsetDateTime createdAt;
    /** 最近更新时间。 */
    private OffsetDateTime updatedAt;

    /** 读取快照主键。 */
    public UUID getId() {
        // 返回快照主键。
        return id;
    }

    /** 设置快照主键。 */
    public void setId(UUID id) {
        // 写入快照主键。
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

    /** 读取工作分支。 */
    public String getWorkBranch() {
        // 返回工作分支。
        return workBranch;
    }

    /** 设置工作分支。 */
    public void setWorkBranch(String workBranch) {
        // 写入工作分支。
        this.workBranch = workBranch;
    }

    /** 读取起点提交。 */
    public String getBaseCommit() {
        // 返回起点提交。
        return baseCommit;
    }

    /** 设置起点提交。 */
    public void setBaseCommit(String baseCommit) {
        // 写入起点提交。
        this.baseCommit = baseCommit;
    }

    /** 读取当前提交。 */
    public String getHeadCommit() {
        // 返回当前提交。
        return headCommit;
    }

    /** 设置当前提交。 */
    public void setHeadCommit(String headCommit) {
        // 写入当前提交。
        this.headCommit = headCommit;
    }

    /** 读取提交说明。 */
    public String getCommitMessage() {
        // 返回提交说明。
        return commitMessage;
    }

    /** 设置提交说明。 */
    public void setCommitMessage(String commitMessage) {
        // 写入提交说明。
        this.commitMessage = commitMessage;
    }

    /** 读取是否已推远程。 */
    public Boolean getPushed() {
        // 返回是否已推远程。
        return pushed;
    }

    /** 设置是否已推远程。 */
    public void setPushed(Boolean pushed) {
        // 写入是否已推远程。
        this.pushed = pushed;
    }

    /** 读取 PR 地址。 */
    public String getPullRequestUrl() {
        // 返回 PR 地址。
        return pullRequestUrl;
    }

    /** 设置 PR 地址。 */
    public void setPullRequestUrl(String pullRequestUrl) {
        // 写入 PR 地址。
        this.pullRequestUrl = pullRequestUrl;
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
