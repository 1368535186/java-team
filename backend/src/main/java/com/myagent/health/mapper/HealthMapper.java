package com.myagent.health.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

/**
 * 数据库连通性探测。{@code SELECT 1} 无法用 Lambda 查询表达，所以写自定义 SQL。
 */
@Mapper
public interface HealthMapper {

    /**
     * 向数据库发送最简单的查询，确认连接可用。
     *
     * @return 成功时为 1
     */
    @Select("SELECT 1")
    Integer ping();
}
