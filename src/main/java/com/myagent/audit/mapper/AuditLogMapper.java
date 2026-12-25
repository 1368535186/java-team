package com.myagent.audit.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.myagent.audit.po.AuditLogPO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 审计日志表访问。
 * 常规查询走 MyBatis-Plus Lambda，不手写 SQL。
 */
@Mapper
public interface AuditLogMapper extends BaseMapper<AuditLogPO> {
}
