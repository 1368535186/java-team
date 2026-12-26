package com.myagent.memory.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.myagent.memory.po.MemoryEntryPO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 正式记忆表访问。
 * 常规查询走 MyBatis-Plus Lambda，不手写 SQL。
 */
@Mapper
public interface MemoryEntryMapper extends BaseMapper<MemoryEntryPO> {
}
