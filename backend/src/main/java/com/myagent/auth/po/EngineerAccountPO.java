package com.myagent.auth.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * 研发工程师账号，对应表 {@code engineer_account}。
 * 密码只存 bcrypt 哈希，不明文保存。
 */
@TableName("engineer_account")
public class EngineerAccountPO {

    /** 账号主键。插入时由应用写入 UUID。 */
    @TableId(type = IdType.INPUT)
    private UUID id;
    /** 登录名，全局唯一。演示账号为 demo。 */
    private String username;
    /** bcrypt 密码哈希，对应库字段 password_hash。 */
    private String passwordHash;
    /** 界面展示名，例如「演示工程师」。 */
    private String displayName;
    /** 账号状态：ACTIVE 可登录，DISABLED 不可登录。 */
    private String status;
    /** 创建时间。 */
    private OffsetDateTime createdAt;
    /** 最近更新时间，由表触发器维护。 */
    private OffsetDateTime updatedAt;

    /** 读取账号主键。 */
    public UUID getId() {
        // 返回当前账号主键。
        return id;
    }

    /** 设置账号主键。 */
    public void setId(UUID id) {
        // 写入账号主键。
        this.id = id;
    }

    /** 读取登录名。 */
    public String getUsername() {
        // 返回登录名。
        return username;
    }

    /** 设置登录名。 */
    public void setUsername(String username) {
        // 写入登录名。
        this.username = username;
    }

    /** 读取密码哈希。 */
    public String getPasswordHash() {
        // 返回 bcrypt 哈希，不返回明文。
        return passwordHash;
    }

    /** 设置密码哈希。 */
    public void setPasswordHash(String passwordHash) {
        // 写入 bcrypt 哈希。
        this.passwordHash = passwordHash;
    }

    /** 读取展示名。 */
    public String getDisplayName() {
        // 返回界面展示名。
        return displayName;
    }

    /** 设置展示名。 */
    public void setDisplayName(String displayName) {
        // 写入界面展示名。
        this.displayName = displayName;
    }

    /** 读取账号状态。 */
    public String getStatus() {
        // 返回账号状态。
        return status;
    }

    /** 设置账号状态。 */
    public void setStatus(String status) {
        // 写入账号状态。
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
