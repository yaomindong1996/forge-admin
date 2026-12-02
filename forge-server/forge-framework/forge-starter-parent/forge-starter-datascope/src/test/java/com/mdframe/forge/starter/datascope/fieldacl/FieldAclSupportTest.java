package com.mdframe.forge.starter.datascope.fieldacl;

import com.mdframe.forge.starter.datascope.model.FieldAclDecision;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

class FieldAclSupportTest {

    @Test
    void hideRemovesFieldMaskRewritesValueAndStripBlocksWrite() {
        FieldAclDecision decision = FieldAclDecision.builder()
                .hiddenFields(java.util.Set.of("salary"))
                .maskedFields(Map.of("phone", FieldAclDecision.MaskRule.builder()
                        .field("phone")
                        .maskRule("PHONE")
                        .build()))
                .readonlyFields(java.util.Set.of("phone"))
                .build();

        Map<String, Object> row = new HashMap<>();
        row.put("salary", 12000);
        row.put("phone", "13812345678");
        row.put("name", "Alice");
        FieldAclSupport.applyReadMap(row, decision);
        assertFalse(row.containsKey("salary"));
        assertEquals("138****5678", row.get("phone"));
        assertEquals("Alice", row.get("name"));

        Map<String, Object> write = new HashMap<>();
        write.put("salary", 1);
        write.put("phone", "13900000000");
        write.put("name", "Bob");
        FieldAclSupport.stripWriteMap(write, decision);
        assertNull(write.get("salary"));
        assertNull(write.get("phone"));
        assertEquals("Bob", write.get("name"));
    }

    @Test
    void allStarMask() {
        Object masked = FieldAclSupport.defaultMask("secret", FieldAclDecision.MaskRule.builder()
                .maskRule("ALL_STAR")
                .build());
        assertEquals("****", masked);
        Map<String, Object> payload = FieldAclSupport.toEffectivePayload(FieldAclDecision.empty());
        assertEquals(List.of(), payload.get("hiddenFields"));
        assertEquals(List.of(), payload.get("maskedFields"));
    }
}
