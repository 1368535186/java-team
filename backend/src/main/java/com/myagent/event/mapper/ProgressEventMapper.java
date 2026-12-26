package com.myagent.event.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.myagent.event.po.ProgressEventPO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 进度事件表访问。
 * 常规查询走 MyBatis-Plus Lambda，不手写 SQL。
 */
@Mapper
public interface ProgressEventMapper extends BaseMapper<ProgressEventPO> {
}
