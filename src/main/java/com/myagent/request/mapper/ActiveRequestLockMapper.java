package com.myagent.request.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.myagent.request.po.ActiveRequestLockPO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ActiveRequestLockMapper extends BaseMapper<ActiveRequestLockPO> {
}
