package com.mdframe.forge.plugin.generator.service.businessapp;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 应用发布：有未发布改动（CHANGED）的对象禁止只钉住旧版本 / markDesignPublished 假发布。
 */
@DisplayName("application publish CHANGED must really publish")
class BusinessApplicationPublishChangedContractTest {

    @Test
    @DisplayName("CHANGED objects are excluded from existingVersion short-circuit")
    void changedStatusCannotReuseExistingVersionOnly() throws IOException {
        String source = readJava(
                "com/mdframe/forge/plugin/generator/service/businessapp/BusinessApplicationPublishService.java");
        assertTrue(source.contains("BusinessObjectDesignStatus.PUBLISHED.matches(object.getDesignStatus())"),
                "only PUBLISHED may reuse existingVersion");
        assertTrue(source.contains("有改动（CHANGED 等）必须真正重发")
                        || source.contains("CHANGED"),
                "CHANGED must be called out in publishObjects");
        // 禁止「有 existingVersion 就跳过」而不看 designStatus
        assertFalse(source.replaceAll("\\s+", " ").matches(
                        ".*if \\(existingVersion != null\\) \\{ result\\.put\\(objectId, existingVersion\\); continue; \\}.*"),
                "must not short-circuit solely on existingVersion");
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
