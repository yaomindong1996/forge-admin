package com.mdframe.forge.plugin.generator.mapper;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 低代码写路径必须能在 MySQL、PostgreSQL、SQL Server 上执行。
 * MySQL 多表 UPDATE JOIN 在另外两库是语法错误，会把设计器保存和模型保存整单回滚。
 */
class PortableUpdateSqlContractTest {

    @Test
    void markChangedByObjectIdUsesSubqueryInsteadOfUpdateJoin() throws IOException {
        String block = updateBlock(read("mapper/BusinessApplicationMapper.xml"), "markChangedByObjectId");

        assertFalse(containsUpdateJoin(block), block);
        assertTrue(block.contains("UPDATE ai_business_application"));
        assertTrue(block.contains("WHEN design_status IN ('PUBLISHED', 'CHANGED') THEN 'CHANGED'"));
        assertTrue(block.contains("ELSE 'DRAFT'"));
        assertTrue(block.contains("tenant_id = #{tenantId}"));
        assertTrue(block.contains("del_flag = '0'"));
        assertTrue(block.contains("FROM ai_business_application_object ao"));
        assertTrue(block.contains("ao.tenant_id = #{tenantId}"));
        assertTrue(block.contains("ao.object_id = #{objectId}"));
        assertTrue(block.contains("ao.application_id"));
    }

    @Test
    void updateRequiredByTableRefUsesSubqueryInsteadOfUpdateJoin() throws IOException {
        String block = updateBlock(read("mapper/GenTableColumnMapper.xml"), "updateRequiredByTableRef");

        assertFalse(containsUpdateJoin(block), block);
        assertTrue(block.contains("UPDATE gen_table_column"));
        assertTrue(block.contains("CASE column_name"));
        assertTrue(block.contains("#{column.columnName}"));
        assertTrue(block.contains("#{column.required}"));
        assertTrue(block.contains("FROM gen_table t"));
        assertTrue(block.contains("t.table_id = #{tableId}"));
        assertTrue(block.contains("t.table_name = #{tableName}"));
    }

    private static boolean containsUpdateJoin(String sql) {
        String normalized = sql.replaceAll("\\s+", " ").toUpperCase();
        return normalized.contains("UPDATE ") && normalized.contains(" JOIN ");
    }

    private static String updateBlock(String xml, String id) {
        int start = xml.indexOf("<update id=\"" + id + "\"");
        int end = xml.indexOf("</update>", start);
        assertTrue(start >= 0 && end > start, id);
        return xml.substring(start, end);
    }

    private static String read(String relativePath) throws IOException {
        Path current = Path.of("").toAbsolutePath();
        for (int depth = 0; depth < 8 && current != null; depth++) {
            Path direct = current.resolve("src/main/resources").resolve(relativePath);
            if (Files.exists(direct)) {
                return Files.readString(direct);
            }
            Path nested = current.resolve(
                    "forge-server/forge-framework/forge-plugin-parent/forge-plugin-generator/src/main/resources")
                    .resolve(relativePath);
            if (Files.exists(nested)) {
                return Files.readString(nested);
            }
            current = current.getParent();
        }
        throw new IOException("missing mapper xml: " + relativePath);
    }
}
