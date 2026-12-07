package com.mdframe.forge.plugin.generator.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JdbcLimitTest {

    @Test
    void detectsSqlServerFromProductNameOrJdbcUrl() {
        assertTrue(JdbcLimit.isSqlServerProduct("Microsoft SQL Server", null));
        assertTrue(JdbcLimit.isSqlServerProduct(null, "jdbc:sqlserver://localhost:1433;databaseName=forge"));
        assertFalse(JdbcLimit.isSqlServerProduct("MySQL", "jdbc:mysql://localhost/forge"));
        assertFalse(JdbcLimit.isSqlServerProduct("PostgreSQL", "jdbc:postgresql://localhost/forge"));
    }

    @Test
    void appendsLimitOnMysqlAndOffsetFetchOnSqlServer() {
        assertEquals("SELECT 1 LIMIT :limit", JdbcLimit.appendRowLimit("SELECT 1", false, ":limit"));
        assertEquals("SELECT 1 OFFSET 0 ROWS FETCH NEXT :limit ROWS ONLY",
                JdbcLimit.appendRowLimit("SELECT 1", true, ":limit"));
    }
}
