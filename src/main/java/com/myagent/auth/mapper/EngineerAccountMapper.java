package com.myagent.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.myagent.auth.po.EngineerAccountPO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 工程师账号表访问。
 * 常规查询走 MyBatis-Plus Lambda，不手写 SQL。
 */
@Mapper
public interface EngineerAccountMapper extends BaseMapper<EngineerAccountPO> {
}
