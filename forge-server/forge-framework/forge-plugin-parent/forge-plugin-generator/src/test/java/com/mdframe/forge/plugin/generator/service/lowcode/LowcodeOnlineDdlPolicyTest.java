package com.mdframe.forge.plugin.generator.service.lowcode;

import com.mdframe.forge.plugin.generator.service.lowcode.runtime.RuntimeDatabaseDialect;
import com.mdframe.forge.plugin.generator.service.lowcode.runtime.SqlServerRuntimeDatabaseDialect;
import com.mdframe.forge.starter.core.exception.BusinessException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LowcodeOnlineDdlPolicyTest {

    @Test
    void additiveAndCommentStatementsKeepOnlineWhitelist() {
        for (String ddl : List.of(
                "CREATE TABLE IF NOT EXISTS t_order (id bigint)",
                "ALTER TABLE t_order ADD COLUMN memo varchar(100)",
                "ALTER TABLE t_order ADD (memo varchar(100))",
                "ALTER TABLE t_order ADD KEY idx_memo (memo)",
                "ALTER TABLE t_order ADD UNIQUE KEY uk_code (code)",
                "CREATE INDEX idx_code ON t_order(code)",
                "CREATE UNIQUE INDEX uk_code ON t_order(code)",
                "COMMENT ON TABLE t_order IS '订单'")) {
            assertTrue(LowcodeOnlineDdlPolicy.isSafeOnlineDdl(ddl), ddl);
            assertDoesNotThrow(() -> LowcodeOnlineDdlPolicy.assertSafeDdl(ddl));
        }
    }

    @Test
    void sqlServerAddColumnAndDescriptionStayOnTheOnlineWhitelist() {
        SqlServerRuntimeDatabaseDialect dialect = new SqlServerRuntimeDatabaseDialect();
        RuntimeDatabaseDialect.DdlColumn amount = new RuntimeDatabaseDialect.DdlColumn(
                "amount", "decimal(18,2)", false, null, null, "金额", false);
        RuntimeDatabaseDialect.DdlColumn id = new RuntimeDatabaseDialect.DdlColumn(
                "id", "bigint", true, null, null, "主键", true);

        assertTrue(LowcodeOnlineDdlPolicy.isSafeOnlineDdl(dialect.addColumnSql("biz_order", amount)));
        for (String sql : dialect.afterAddColumnSql("biz_order", amount)) {
            assertTrue(LowcodeOnlineDdlPolicy.isSafeOnlineDdl(sql), sql);
        }
        List<String> modify = dialect.modifyColumnSql("biz_order", amount);
        assertFalse(LowcodeOnlineDdlPolicy.isSafeOnlineDdl(modify.get(0)), modify.get(0));
        assertTrue(LowcodeOnlineDdlPolicy.isSafeOnlineDdl(modify.get(1)), modify.get(1));
        for (String sql : dialect.afterCreateTableSql("biz_order", "业务订单", List.of(id, amount), List.of())) {
            assertTrue(LowcodeOnlineDdlPolicy.isSafeOnlineDdl(sql), sql);
        }

        assertFalse(LowcodeOnlineDdlPolicy.isSafeOnlineDdl(
                "ALTER TABLE [biz_order] ADD CONSTRAINT [pk_biz_order] PRIMARY KEY ([id])"));
        assertFalse(LowcodeOnlineDdlPolicy.isSafeOnlineDdl(
                "EXEC xp_cmdshell 'whoami'"));
    }

    @Test
    void destructiveOrUnknownStatementsAreRejected() {
        for (String ddl : List.of(
                "ALTER TABLE t_order MODIFY COLUMN memo text",
                "ALTER TABLE t_order DROP COLUMN memo",
                "DROP TABLE t_order",
                " ")) {
            assertFalse(LowcodeOnlineDdlPolicy.isSafeOnlineDdl(ddl), ddl);
            assertThrows(BusinessException.class, () -> LowcodeOnlineDdlPolicy.assertSafeDdl(ddl));
        }
    }

    @Test
    void previewCheckUsesTheSamePredicate() {
        assertFalse(LowcodeOnlineDdlPolicy.containsUnsafeOnlineDdl(null));
        assertFalse(LowcodeOnlineDdlPolicy.containsUnsafeOnlineDdl(List.of(" ", "CREATE TABLE t_order (id bigint)")));
        assertTrue(LowcodeOnlineDdlPolicy.containsUnsafeOnlineDdl(List.of(
                "CREATE TABLE t_order (id bigint)", "ALTER TABLE t_order DROP COLUMN memo")));
    }
}
