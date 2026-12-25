package com.myagent.orchestration.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.myagent.orchestration.po.CollaborationRunPO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 角色执行记录表访问。
 * 常规查询走 MyBatis-Plus Lambda，不手写 SQL。
 */
@Mapper
public interface CollaborationRunMapper extends BaseMapper<CollaborationRunPO> {
}
