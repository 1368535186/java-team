package com.myagent.execution.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.myagent.execution.po.TestExecutionPO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 测试执行表访问。
 * 常规查询走 MyBatis-Plus Lambda，不手写 SQL。
 */
@Mapper
public interface TestExecutionMapper extends BaseMapper<TestExecutionPO> {
}
