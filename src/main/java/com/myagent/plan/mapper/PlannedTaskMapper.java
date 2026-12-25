package com.myagent.plan.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.myagent.plan.po.PlannedTaskPO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 分派任务表访问。
 * 常规查询走 MyBatis-Plus Lambda，不手写 SQL。
 */
@Mapper
public interface PlannedTaskMapper extends BaseMapper<PlannedTaskPO> {
}
