package com.myagent.persistence;

import org.apache.ibatis.type.BaseTypeHandler;
import org.apache.ibatis.type.JdbcType;

import java.sql.CallableStatement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;

/**
 * PostgreSQL {@code jsonb} 与 JSON 文本的类型转换。
 * 只挂在需要 jsonb 的字段上，避免把普通字符串列也当成 jsonb。
 */
public class JsonbTypeHandler extends BaseTypeHandler<String> {

    /**
     * 把 JSON 文本按 jsonb 写入。
     *
     * @param ps        预编译语句
     * @param i         参数位置
     * @param parameter JSON 文本
     * @param jdbcType  JDBC 类型
     */
    @Override
    public void setNonNullParameter(PreparedStatement ps, int i, String parameter, JdbcType jdbcType)
            throws SQLException {
        // 用 OTHER 交给 PostgreSQL 驱动按 jsonb 接收 JSON 文本。
        ps.setObject(i, parameter, Types.OTHER);
    }

    /**
     * 按列名读取 jsonb。
     *
     * @param rs         结果集
     * @param columnName 列名
     * @return JSON 文本，空列返回 null
     */
    @Override
    public String getNullableResult(ResultSet rs, String columnName) throws SQLException {
        // 按列名取出 jsonb 文本。
        return rs.getString(columnName);
    }

    /**
     * 按列下标读取 jsonb。
     *
     * @param rs          结果集
     * @param columnIndex 列下标
     * @return JSON 文本，空列返回 null
     */
    @Override
    public String getNullableResult(ResultSet rs, int columnIndex) throws SQLException {
        // 按列下标取出 jsonb 文本。
        return rs.getString(columnIndex);
    }

    /**
     * 从存储过程结果读取 jsonb。
     *
     * @param cs          存储过程语句
     * @param columnIndex 列下标
     * @return JSON 文本，空列返回 null
     */
    @Override
    public String getNullableResult(CallableStatement cs, int columnIndex) throws SQLException {
        // 按列下标取出 jsonb 文本。
        return cs.getString(columnIndex);
    }
}
