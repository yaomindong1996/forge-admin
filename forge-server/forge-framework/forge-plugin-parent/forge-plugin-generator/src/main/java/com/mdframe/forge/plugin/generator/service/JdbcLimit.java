package com.mdframe.forge.plugin.generator.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;
import java.util.Locale;

/**
 * 平台库 JDBC 不经过 MyBatis 方言拦截器。SQL Server 不接受 {@code LIMIT}，
 * 这里按产品名选择 {@code LIMIT} 或 {@code OFFSET/FETCH}。
 * <p>{@code limitExpression} 只能是字面量或命名参数（如 {@code 1}、{@code :limit}），不能拼用户输入。
 * SQL Server 分支要求语句里已经有 {@code ORDER BY}。
 */
public final class JdbcLimit {

    private JdbcLimit() {
    }

    /**
     * @return {@code true}/{@code false} 表示已确认；{@code null} 表示这次没能探测，调用方不要缓存
     */
    public static Boolean detectSqlServer(NamedParameterJdbcTemplate jdbc) {
        if (jdbc == null) {
            return null;
        }
        try {
            JdbcTemplate template = jdbc.getJdbcTemplate();
            if (template == null) {
                return null;
            }
            DataSource dataSource = template.getDataSource();
            if (dataSource == null) {
                return null;
            }
            try (Connection connection = dataSource.getConnection()) {
                DatabaseMetaData meta = connection.getMetaData();
                return isSqlServerProduct(meta.getDatabaseProductName(), meta.getURL());
            }
        } catch (SQLException | RuntimeException ex) {
            return null;
        }
    }

    public static boolean isSqlServerProduct(String productName, String jdbcUrl) {
        String product = productName == null ? "" : productName.toLowerCase(Locale.ROOT);
        String url = jdbcUrl == null ? "" : jdbcUrl.toLowerCase(Locale.ROOT);
        return product.contains("sql server") || url.contains("jdbc:sqlserver:");
    }

    public static String appendRowLimit(String sql, boolean sqlServer, String limitExpression) {
        if (sqlServer) {
            return sql + " OFFSET 0 ROWS FETCH NEXT " + limitExpression + " ROWS ONLY";
        }
        return sql + " LIMIT " + limitExpression;
    }
}
