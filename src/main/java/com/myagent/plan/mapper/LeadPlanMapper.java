package com.myagent.plan.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.myagent.plan.po.LeadPlanPO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 负责人计划表访问。
 * 常规查询走 MyBatis-Plus Lambda，不手写 SQL。
 */
@Mapper
public interface LeadPlanMapper extends BaseMapper<LeadPlanPO> {
}
