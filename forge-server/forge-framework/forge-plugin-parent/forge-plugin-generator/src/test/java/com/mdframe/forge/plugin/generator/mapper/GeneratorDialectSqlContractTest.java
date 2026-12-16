package com.mdframe.forge.plugin.generator.mapper;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 高风险 generator Mapper：禁止「裸」MySQL 方言（与 scripts/check-mapper-dialect.py 同语义）。
 */
@DisplayName("generator mapper dialect contract")
class GeneratorDialectSqlContractTest {

    private static final List<String> HIGH_RISK = List.of(
            "mapper/BusinessApplicationMapper.xml",
            "mapper/BusinessProcessMapper.xml",
            "mapper/AiCrudConfigMapper.xml",
            "mapper/DataAuditCursorMapper.xml",
            "mapper/BusinessQuantityLockMapper.xml"
    );

    private static final Pattern CHOOSE_WITH_PG = Pattern.compile(
            "(?is)<choose\\b[^>]*>.*?_databaseId\\s*==\\s*['\"]postgresql['\"].*?</choose>");
    private static final Pattern XML_COMMENT = Pattern.compile("(?s)<!--.*?-->");

    @Test
    @DisplayName("high-risk mappers must not use naked MySQL-only fragments")
    void highRiskMappersForbidMysqlOnlyFragments() throws IOException {
        for (String relative : HIGH_RISK) {
            String xml = scrub(read(relative));
            assertFalse(xml.matches("(?is).*\\bFIND_IN_SET\\s*\\(.*"), relative + " FIND_IN_SET");
            assertFalse(xml.matches("(?is).*\\bJSON_LENGTH\\s*\\(.*"), relative + " JSON_LENGTH");
            assertFalse(xml.matches("(?is).*\\bTIMESTAMPDIFF\\s*\\(.*"), relative + " TIMESTAMPDIFF");
            assertFalse(xml.matches("(?is).*CAST\\s*\\([^)]*AS\\s+CHAR\\b.*"), relative + " CAST AS CHAR");
            // UPDATE ... JOIN 由 PortableUpdateSqlContractTest 针对写路径专项锁定
        }
    }

    @Test
    @DisplayName("FOR UPDATE paths must not combine with LIMIT 1 on primary key lock")
    void forUpdateMustNotFollowLimitOnPkLock() throws IOException {
        String process = read("mapper/BusinessProcessMapper.xml");
        assertTrue(process.contains("主键等值查询禁用 LIMIT 1")
                        || !process.matches("(?is).*FOR UPDATE.*LIMIT\\s+1.*"),
                "BusinessProcessMapper must keep FOR UPDATE portable");
        String audit = read("mapper/DataAuditCursorMapper.xml");
        assertTrue(audit.contains("禁用 LIMIT 1") || !audit.matches("(?is).*FOR UPDATE.*LIMIT\\s+1.*"),
                "DataAuditCursorMapper must keep FOR UPDATE portable");
    }

    private static String scrub(String raw) {
        String text = XML_COMMENT.matcher(raw).replaceAll(" ");
        String prev = null;
        while (!text.equals(prev)) {
            prev = text;
            text = CHOOSE_WITH_PG.matcher(text).replaceAll(" ");
        }
        return text;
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
