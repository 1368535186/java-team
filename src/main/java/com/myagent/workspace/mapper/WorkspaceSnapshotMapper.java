package com.myagent.workspace.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.myagent.workspace.po.WorkspaceSnapshotPO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 工作区快照表访问。
 * 常规查询走 MyBatis-Plus Lambda，不手写 SQL。
 */
@Mapper
public interface WorkspaceSnapshotMapper extends BaseMapper<WorkspaceSnapshotPO> {
}
