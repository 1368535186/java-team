package com.myagent.persistence;

import org.apache.ibatis.type.BaseTypeHandler;
import org.apache.ibatis.type.JdbcType;
import org.apache.ibatis.type.MappedJdbcTypes;
import org.apache.ibatis.type.MappedTypes;

import java.sql.CallableStatement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;

/**
 * PostgreSQL {@code uuid} 与 Java {@link UUID} 的类型转换。
 * MyBatis 默认找不到 UUID 的 TypeHandler，写入主键时必须注册这个类。
 */
@MappedTypes(UUID.class)
@MappedJdbcTypes(value = JdbcType.OTHER, includeNullJdbcType = true)
public class UuidTypeHandler extends BaseTypeHandler<UUID> {

    /**
     * 把 UUID 写入 PreparedStatement。
     *
     * @param ps        预编译语句
     * @param i         参数位置
     * @param parameter UUID 值
     * @param jdbcType  JDBC 类型
     */
    @Override
    public void setNonNullParameter(PreparedStatement ps, int i, UUID parameter, JdbcType jdbcType)
            throws SQLException {
        // PostgreSQL 驱动可以直接绑定 UUID 对象。
        ps.setObject(i, parameter);
    }

    /**
     * 按列名读取 UUID。
     *
     * @param rs         结果集
     * @param columnName 列名
     * @return UUID，空列返回 null
     */
    @Override
    public UUID getNullableResult(ResultSet rs, String columnName) throws SQLException {
        // 按列名取出 UUID。
        return rs.getObject(columnName, UUID.class);
    }

    /**
     * 按列下标读取 UUID。
     *
     * @param rs          结果集
     * @param columnIndex 列下标
     * @return UUID，空列返回 null
     */
    @Override
    public UUID getNullableResult(ResultSet rs, int columnIndex) throws SQLException {
        // 按列下标取出 UUID。
        return rs.getObject(columnIndex, UUID.class);
    }

    /**
     * 从存储过程结果读取 UUID。
     *
     * @param cs          存储过程语句
     * @param columnIndex 列下标
     * @return UUID，空列返回 null
     */
    @Override
    public UUID getNullableResult(CallableStatement cs, int columnIndex) throws SQLException {
        // 按列下标取出 UUID。
        return cs.getObject(columnIndex, UUID.class);
    }
}
