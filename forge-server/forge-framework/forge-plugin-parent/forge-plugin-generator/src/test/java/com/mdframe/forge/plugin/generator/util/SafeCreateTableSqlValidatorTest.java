package com.mdframe.forge.plugin.generator.util;

import com.mdframe.forge.starter.core.exception.BusinessException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SafeCreateTableSqlValidatorTest {

    @Test
    void shouldAcceptSingleCreateTable() {
        String sql = "CREATE TABLE demo_item (id bigint primary key, name varchar(64))";
        assertEquals(sql, SafeCreateTableSqlValidator.validate(sql));
    }

    @Test
    void shouldRejectMultiStatementCommentAndQueryCreate() {
        assertThrows(BusinessException.class,
                () -> SafeCreateTableSqlValidator.validate("CREATE TABLE a (id int); DROP TABLE a"));
        assertThrows(BusinessException.class,
                () -> SafeCreateTableSqlValidator.validate("CREATE TABLE a (id int) -- comment"));
        assertThrows(BusinessException.class,
                () -> SafeCreateTableSqlValidator.validate("CREATE TABLE a AS SELECT 1"));
        assertThrows(BusinessException.class,
                () -> SafeCreateTableSqlValidator.validate("SELECT * FROM sys_user"));
        assertThrows(BusinessException.class,
                () -> SafeCreateTableSqlValidator.validate("CREATE TABLE other.a (id int)"));
    }
}
