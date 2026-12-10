package com.mdframe.forge.plugin.capability.opengateway.mapper;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 幂等快照清理走 JDBC 批删。方言拦截器不改写 DELETE，
 * PostgreSQL / SQL Server 必须在 Mapper 里给出可执行语句。
 */
class OpenapiIdempotencyCleanupSqlContractTest {

    @Test
    void deleteExpiredUsesDialectSpecificStatements() throws IOException {
        String xml = Files.readString(resolveMapper());
        String mysql = deleteBlock(xml, "deleteExpired\"");
        String postgresql = deleteBlock(xml, "deleteExpired\" databaseId=\"postgresql\"");
        String sqlServer = deleteBlock(xml, "deleteExpired\" databaseId=\"sqlserver\"");

        assertTrue(mysql.contains("LIMIT #{limit}"), mysql);
        assertFalse(mysql.contains("databaseId"), mysql);

        assertTrue(postgresql.contains("USING ("), postgresql);
        assertTrue(postgresql.contains("LIMIT #{limit}"), postgresql);
        assertFalse(postgresql.contains("DELETE FROM ai_capability_openapi_idempotency\n        WHERE"),
                postgresql);

        assertTrue(sqlServer.contains("DELETE TOP (#{limit})"), sqlServer);
        assertFalse(sqlServer.contains("LIMIT"), sqlServer);
        assertFalse(sqlServer.contains("FOR UPDATE"), sqlServer);
    }

    private static String deleteBlock(String xml, String idAttribute) {
        int start = xml.indexOf("<delete id=\"" + idAttribute);
        int end = xml.indexOf("</delete>", start);
        return xml.substring(start, end);
    }

    private static Path resolveMapper() {
        Path relative = Path.of(
                "src/main/resources/mapper/AiCapabilityOpenapiIdempotencyMapper.xml");
        Path current = Path.of("").toAbsolutePath();
        for (int depth = 0; depth < 8 && current != null; depth++) {
            Path direct = current.resolve(relative);
            if (Files.exists(direct)) {
                return direct;
            }
            Path nested = current.resolve(
                    "forge-server/forge-framework/forge-plugin-parent/forge-plugin-capability-parent/forge-plugin-capability-platform")
                    .resolve(relative);
            if (Files.exists(nested)) {
                return nested;
            }
            current = current.getParent();
        }
        return relative;
    }
}
