package com.myagent.request.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.myagent.request.po.ActiveRequestLockPO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 进行中请求全局锁表访问。
 * 常规查询走 MyBatis-Plus Lambda，不手写 SQL。
 */
@Mapper
public interface ActiveRequestLockMapper extends BaseMapper<ActiveRequestLockPO> {
}
