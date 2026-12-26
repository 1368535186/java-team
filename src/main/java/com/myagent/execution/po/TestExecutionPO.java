package com.myagent.execution.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * 测试执行记录，对应表 {@code test_execution}。
 */
@TableName("test_execution")
public class TestExecutionPO {

    /** 测试执行主键。 */
    @TableId(type = IdType.INPUT)
    private UUID id;
    /** 所属研发请求。 */
    private UUID requestId;
    /** 对应角色执行记录，可空。 */
    private UUID runId;
    /** 执行命令。 */
    private String command;
    /** 执行状态。 */
    private String status;
    /** 退出码。 */
    private Integer exitCode;
    /** 日志摘要。 */
    private String logExcerpt;
    /** 完整日志路径。 */
    private String logPath;
    /** 开始时间。 */
    private OffsetDateTime startedAt;
    /** 结束时间。 */
    private OffsetDateTime finishedAt;

    /** 读取测试执行主键。 */
    public UUID getId() {
        // 返回测试执行主键。
        return id;
    }

    /** 设置测试执行主键。 */
    public void setId(UUID id) {
        // 写入测试执行主键。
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

    /** 读取角色执行记录。 */
    public UUID getRunId() {
        // 返回角色执行记录 ID。
        return runId;
    }

    /** 设置角色执行记录。 */
    public void setRunId(UUID runId) {
        // 写入角色执行记录 ID。
        this.runId = runId;
    }

    /** 读取执行命令。 */
    public String getCommand() {
        // 返回执行命令。
        return command;
    }

    /** 设置执行命令。 */
    public void setCommand(String command) {
        // 写入执行命令。
        this.command = command;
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

    /** 读取退出码。 */
    public Integer getExitCode() {
        // 返回退出码。
        return exitCode;
    }

    /** 设置退出码。 */
    public void setExitCode(Integer exitCode) {
        // 写入退出码。
        this.exitCode = exitCode;
    }

    /** 读取日志摘要。 */
    public String getLogExcerpt() {
        // 返回日志摘要。
        return logExcerpt;
    }

    /** 设置日志摘要。 */
    public void setLogExcerpt(String logExcerpt) {
        // 写入日志摘要。
        this.logExcerpt = logExcerpt;
    }

    /** 读取完整日志路径。 */
    public String getLogPath() {
        // 返回完整日志路径。
        return logPath;
    }

    /** 设置完整日志路径。 */
    public void setLogPath(String logPath) {
        // 写入完整日志路径。
        this.logPath = logPath;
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
