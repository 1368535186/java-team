package com.myagent.artifact.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.myagent.artifact.po.ArtifactPO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 协作产物表访问。
 * 常规查询走 MyBatis-Plus Lambda，不手写 SQL。
 */
@Mapper
public interface ArtifactMapper extends BaseMapper<ArtifactPO> {
}
