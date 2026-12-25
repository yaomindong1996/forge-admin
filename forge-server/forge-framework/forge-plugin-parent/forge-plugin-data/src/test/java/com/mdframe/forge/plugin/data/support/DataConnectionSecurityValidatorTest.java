package com.mdframe.forge.plugin.data.support;

import com.mdframe.forge.starter.core.exception.BusinessException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DataConnectionSecurityValidatorTest {

    private final DataConnectionSecurityValidator validator =
            new DataConnectionSecurityValidator(new SqlSafetyValidator());

    @Test
    void shouldAllowPublicMysqlTargetForNonAdmin() {
        assertDoesNotThrow(() -> validator.validate(
                "MYSQL",
                "com.mysql.cj.jdbc.Driver",
                "jdbc:mysql://8.8.8.8:3306/forge",
                "SELECT 1",
                false));
    }

    @Test
    void shouldRejectLoopbackUnlessAdminAndRejectUnknownDriver() {
        assertThrows(BusinessException.class, () -> validator.validate(
                "MYSQL",
                "com.mysql.cj.jdbc.Driver",
                "jdbc:mysql://127.0.0.1:3306/forge",
                "SELECT 1",
                false));
        assertDoesNotThrow(() -> validator.validate(
                "MYSQL",
                "com.mysql.cj.jdbc.Driver",
                "jdbc:mysql://127.0.0.1:3306/forge",
                "SELECT 1",
                true));
        assertThrows(BusinessException.class, () -> validator.validate(
                "MYSQL",
                "com.evil.Driver",
                "jdbc:mysql://8.8.8.8:3306/forge",
                "SELECT 1",
                true));
        assertThrows(BusinessException.class, () -> validator.validate(
                "MYSQL",
                "com.mysql.cj.jdbc.Driver",
                "jdbc:mysql://8.8.8.8:3306/forge",
                "DELETE FROM demo",
                true));
    }
}
