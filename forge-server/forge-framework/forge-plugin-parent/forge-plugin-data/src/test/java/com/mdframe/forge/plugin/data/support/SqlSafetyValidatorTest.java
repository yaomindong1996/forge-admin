package com.mdframe.forge.plugin.data.support;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SqlSafetyValidatorTest {

    private final SqlSafetyValidator validator = new SqlSafetyValidator();

    @Test
    void shouldAllowSingleSelectAndDataScopePlaceholder() {
        assertDoesNotThrow(() -> validator.validate("SELECT id, name FROM demo_item WHERE tenant_id = 1"));
        assertDoesNotThrow(() -> validator.validate(
                "SELECT id FROM demo_item WHERE 1=1 /*DATA_SCOPE*/"));
        assertDoesNotThrow(() -> validator.validate(
                "SELECT d.title FROM dataset_orders d WHERE (d.kind = :first OR d.kind = :second) /*DATA_SCOPE*/"));
        assertDoesNotThrow(() -> validator.validate(
                "WITH cte AS (SELECT 1 AS id) SELECT id FROM cte"));
    }

    @Test
    void shouldRejectWriteMultiStatementAndCommentBypass() {
        assertThrows(IllegalArgumentException.class, () -> validator.validate("DELETE FROM demo_item"));
        assertThrows(IllegalArgumentException.class, () -> validator.validate("SELECT 1; DROP TABLE demo_item"));
        assertThrows(IllegalArgumentException.class, () -> validator.validate("SELECT 1 -- comment"));
        assertThrows(IllegalArgumentException.class, () -> validator.validate("SELECT 1 /* hidden */"));
        assertThrows(IllegalArgumentException.class, () -> validator.validate("UPDATE demo_item SET name = 'x'"));
    }
}
