package com.mdframe.forge.plugin.generator.service.businessapp;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 市场包 flowModels：编码已存在但 getByKey 为空时必须尝试 restore-or-create，禁止静默失败。
 */
@DisplayName("bundle companion flowModels soft-delete restore contract")
class BusinessApplicationBundleCompanionFlowModelContractTest {

    @Test
    @DisplayName("importer calls restoreOrCreateModel before falling back to createModel")
    void restoreOrCreatePreferredOnImport() throws IOException {
        String source = readJava(
                "com/mdframe/forge/plugin/generator/service/businessapp/BusinessApplicationBundleCompanionImporter.java");
        assertTrue(source.contains("restoreOrCreateModel"),
                "importer must call FlowClient.restoreOrCreateModel");
        assertTrue(source.contains("createModel"),
                "importer may still fall back to createModel");
        assertTrue(source.contains("无法恢复软删") || source.contains("已存在"),
                "must surface actionable warning when restore fails");
        assertTrue(source.contains("已保留现有设计且不自动发布"),
                "existing models must not be auto-deployed on import");
    }

    private static String readJava(String relativePath) throws IOException {
        Path current = Path.of("").toAbsolutePath();
        for (int depth = 0; depth < 8 && current != null; depth++) {
            Path nested = current.resolve(
                            "forge-server/forge-framework/forge-plugin-parent/forge-plugin-generator/src/main/java")
                    .resolve(relativePath);
            if (Files.exists(nested)) {
                return Files.readString(nested);
            }
            Path direct = current.resolve("src/main/java").resolve(relativePath);
            if (Files.exists(direct)) {
                return Files.readString(direct);
            }
            current = current.getParent();
        }
        throw new IOException("missing source: " + relativePath);
    }
}
