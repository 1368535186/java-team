package com.myagent.repository.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.myagent.repository.po.RepositoryBindingPO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 可协作仓库表访问。
 * 常规查询走 MyBatis-Plus Lambda，不手写 SQL。
 */
@Mapper
public interface RepositoryBindingMapper extends BaseMapper<RepositoryBindingPO> {
}
