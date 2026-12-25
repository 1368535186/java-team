package com.myagent.repository.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * 可协作仓库绑定，对应表 {@code repository_binding}。
 * 研发请求必须挂到一条仓库绑定上。
 */
@TableName("repository_binding")
public class RepositoryBindingPO {

    /** 仓库绑定主键。 */
    @TableId(type = IdType.INPUT)
    private UUID id;
    /** 仓库显示名，例如「示例事项列表」。 */
    private String name;
    /** 来源类型：SAMPLE 示例仓库，LOCAL 本地仓库。 */
    private String sourceType;
    /** 本地仓库路径。示例仓库为 samples/item-list。 */
    private String localPath;
    /** 默认分支，通常为 main。 */
    private String defaultBranch;
    /** 远程地址，可空。第一版默认不推远程。 */
    private String remoteUrl;
    /** 创建时间。 */
    private OffsetDateTime createdAt;
    /** 最近更新时间，由表触发器维护。 */
    private OffsetDateTime updatedAt;

    /** 读取仓库绑定主键。 */
    public UUID getId() {
        // 返回仓库绑定主键。
        return id;
    }

    /** 设置仓库绑定主键。 */
    public void setId(UUID id) {
        // 写入仓库绑定主键。
        this.id = id;
    }

    /** 读取仓库显示名。 */
    public String getName() {
        // 返回仓库显示名。
        return name;
    }

    /** 设置仓库显示名。 */
    public void setName(String name) {
        // 写入仓库显示名。
        this.name = name;
    }

    /** 读取来源类型。 */
    public String getSourceType() {
        // 返回来源类型。
        return sourceType;
    }

    /** 设置来源类型。 */
    public void setSourceType(String sourceType) {
        // 写入来源类型。
        this.sourceType = sourceType;
    }

    /** 读取本地路径。 */
    public String getLocalPath() {
        // 返回本地仓库路径。
        return localPath;
    }

    /** 设置本地路径。 */
    public void setLocalPath(String localPath) {
        // 写入本地仓库路径。
        this.localPath = localPath;
    }

    /** 读取默认分支。 */
    public String getDefaultBranch() {
        // 返回默认分支。
        return defaultBranch;
    }

    /** 设置默认分支。 */
    public void setDefaultBranch(String defaultBranch) {
        // 写入默认分支。
        this.defaultBranch = defaultBranch;
    }

    /** 读取远程地址。 */
    public String getRemoteUrl() {
        // 返回远程地址，未配置时为空。
        return remoteUrl;
    }

    /** 设置远程地址。 */
    public void setRemoteUrl(String remoteUrl) {
        // 写入远程地址。
        this.remoteUrl = remoteUrl;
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
