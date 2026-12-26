package com.myagent.confirmation.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.myagent.confirmation.po.ConfirmationGatePO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 确认门表访问。
 * 常规查询走 MyBatis-Plus Lambda，不手写 SQL。
 */
@Mapper
public interface ConfirmationGateMapper extends BaseMapper<ConfirmationGatePO> {
}
