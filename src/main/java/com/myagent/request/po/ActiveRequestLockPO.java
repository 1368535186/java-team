package com.myagent.request.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * 进行中研发请求的全局锁，对应表 {@code active_request_lock}。
 * 第一版同一时间只允许一条未结束的研发请求。
 */
@TableName("active_request_lock")
public class ActiveRequestLockPO {

    /** 锁键。库约束要求固定为 GLOBAL。 */
    @TableId(type = IdType.INPUT)
    private String lockKey;
    /** 当前占用该锁的研发请求 ID。 */
    private UUID requestId;
    /** 加锁时间。 */
    private OffsetDateTime lockedAt;

    /** 读取锁键。 */
    public String getLockKey() {
        // 返回锁键。
        return lockKey;
    }

    /** 设置锁键。 */
    public void setLockKey(String lockKey) {
        // 写入锁键，第一版固定为 GLOBAL。
        this.lockKey = lockKey;
    }

    /** 读取占用锁的研发请求 ID。 */
    public UUID getRequestId() {
        // 返回当前占用锁的研发请求 ID。
        return requestId;
    }

    /** 设置占用锁的研发请求 ID。 */
    public void setRequestId(UUID requestId) {
        // 写入占用锁的研发请求 ID。
        this.requestId = requestId;
    }

    /** 读取加锁时间。 */
    public OffsetDateTime getLockedAt() {
        // 返回加锁时间。
        return lockedAt;
    }

    /** 设置加锁时间。 */
    public void setLockedAt(OffsetDateTime lockedAt) {
        // 写入加锁时间。
        this.lockedAt = lockedAt;
    }
}
