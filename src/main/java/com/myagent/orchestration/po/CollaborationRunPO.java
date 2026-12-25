package com.myagent.orchestration.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * 一次角色执行，对应表 {@code collaboration_run}。
 * 返工会新开一条，不覆盖旧记录。
 */
@TableName("collaboration_run")
public class CollaborationRunPO {

    /** 执行记录主键。 */
    @TableId(type = IdType.INPUT)
    private UUID id;
    /** 所属研发请求。 */
    private UUID requestId;
    /** 对应分派任务；负责人自己执行时为空。 */
    private UUID taskId;
    /** 角色，例如 LEAD。 */
    private String role;
    /** 同一请求同一角色的第几次执行。 */
    private Integer attemptNo;
    /** PENDING / RUNNING / SUCCEEDED / FAILED / SKIPPED。 */
    private String status;
    /** 对应 AgentScope userId。 */
    private String agentUserId;
    /** 对应 AgentScope sessionId。 */
    private String agentSessionId;
    /** 本次输入摘要。 */
    private String inputSummary;
    /** 本次输出摘要。 */
    private String outputSummary;
    /** 失败信息。 */
    private String errorMessage;
    /** 开始时间。 */
    private OffsetDateTime startedAt;
    /** 结束时间。 */
    private OffsetDateTime finishedAt;

    /** 读取执行记录主键。 */
    public UUID getId() {
        // 返回执行记录主键。
        return id;
    }

    /** 设置执行记录主键。 */
    public void setId(UUID id) {
        // 写入执行记录主键。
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

    /** 读取分派任务 ID。 */
    public UUID getTaskId() {
        // 返回分派任务 ID。
        return taskId;
    }

    /** 设置分派任务 ID。 */
    public void setTaskId(UUID taskId) {
        // 写入分派任务 ID。
        this.taskId = taskId;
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

    /** 读取执行次数。 */
    public Integer getAttemptNo() {
        // 返回执行次数。
        return attemptNo;
    }

    /** 设置执行次数。 */
    public void setAttemptNo(Integer attemptNo) {
        // 写入执行次数。
        this.attemptNo = attemptNo;
    }

    /** 读取执行状态。 */
    public String getStatus() {
        // 返回执行状态。
        return status;
    }

    /** 设置执行状态。 */
    public void setStatus(String status) {
        // 写入执行状态。
        this.status = status;
    }

    /** 读取 Agent 用户标识。 */
    public String getAgentUserId() {
        // 返回 Agent 用户标识。
        return agentUserId;
    }

    /** 设置 Agent 用户标识。 */
    public void setAgentUserId(String agentUserId) {
        // 写入 Agent 用户标识。
        this.agentUserId = agentUserId;
    }

    /** 读取 Agent 会话标识。 */
    public String getAgentSessionId() {
        // 返回 Agent 会话标识。
        return agentSessionId;
    }

    /** 设置 Agent 会话标识。 */
    public void setAgentSessionId(String agentSessionId) {
        // 写入 Agent 会话标识。
        this.agentSessionId = agentSessionId;
    }

    /** 读取输入摘要。 */
    public String getInputSummary() {
        // 返回输入摘要。
        return inputSummary;
    }

    /** 设置输入摘要。 */
    public void setInputSummary(String inputSummary) {
        // 写入输入摘要。
        this.inputSummary = inputSummary;
    }

    /** 读取输出摘要。 */
    public String getOutputSummary() {
        // 返回输出摘要。
        return outputSummary;
    }

    /** 设置输出摘要。 */
    public void setOutputSummary(String outputSummary) {
        // 写入输出摘要。
        this.outputSummary = outputSummary;
    }

    /** 读取失败信息。 */
    public String getErrorMessage() {
        // 返回失败信息。
        return errorMessage;
    }

    /** 设置失败信息。 */
    public void setErrorMessage(String errorMessage) {
        // 写入失败信息。
        this.errorMessage = errorMessage;
    }

    /** 读取开始时间。 */
    public OffsetDateTime getStartedAt() {
        // 返回开始时间。
        return startedAt;
    }

    /** 设置开始时间。 */
    public void setStartedAt(OffsetDateTime startedAt) {
        // 写入开始时间。
        this.startedAt = startedAt;
    }

    /** 读取结束时间。 */
    public OffsetDateTime getFinishedAt() {
        // 返回结束时间。
        return finishedAt;
    }

    /** 设置结束时间。 */
    public void setFinishedAt(OffsetDateTime finishedAt) {
        // 写入结束时间。
        this.finishedAt = finishedAt;
    }
}
