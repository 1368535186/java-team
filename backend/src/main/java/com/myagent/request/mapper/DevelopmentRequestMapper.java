package com.myagent.request.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.myagent.request.po.DevelopmentRequestPO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 研发请求表访问。
 * 常规查询走 MyBatis-Plus Lambda，不手写 SQL。
 */
@Mapper
public interface DevelopmentRequestMapper extends BaseMapper<DevelopmentRequestPO> {
}
