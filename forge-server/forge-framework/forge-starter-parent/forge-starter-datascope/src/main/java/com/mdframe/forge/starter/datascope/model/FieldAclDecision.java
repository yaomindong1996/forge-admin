package com.mdframe.forge.starter.datascope.model;

import lombok.Builder;
import lombok.Data;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * 当前用户对某业务对象的字段权限决议。
 */
@Data
@Builder
public class FieldAclDecision {

    @Builder.Default
    private Set<String> hiddenFields = new LinkedHashSet<>();

    /** field -> mask meta */
    @Builder.Default
    private Map<String, MaskRule> maskedFields = new LinkedHashMap<>();

    @Builder.Default
    private Set<String> readonlyFields = new LinkedHashSet<>();

    @Builder.Default
    private Set<String> writableFields = new LinkedHashSet<>();

    /** 受限但当前用户可看明文的字段 */
    @Builder.Default
    private Set<String> clearViewFields = new LinkedHashSet<>();

    public static FieldAclDecision empty() {
        return FieldAclDecision.builder().build();
    }

    public void setAccess(String field, FieldAccessLevel level, MaskRule maskRule) {
        hiddenFields.remove(field);
        maskedFields.remove(field);
        readonlyFields.remove(field);
        writableFields.remove(field);
        clearViewFields.remove(field);
        switch (level) {
            case HIDDEN -> hiddenFields.add(field);
            case MASKED -> {
                maskedFields.put(field, maskRule);
                readonlyFields.add(field);
            }
            case READ_ONLY -> {
                readonlyFields.add(field);
                clearViewFields.add(field);
            }
            case EDITABLE -> {
                writableFields.add(field);
                clearViewFields.add(field);
            }
            case INHERIT -> { }
        }
    }

    public boolean isHidden(String field) {
        return field != null && hiddenFields.contains(field);
    }

    public boolean isMasked(String field) {
        return field != null && maskedFields.containsKey(field);
    }

    public boolean canEdit(String field) {
        return field != null && writableFields.contains(field);
    }

    public boolean canViewClear(String field) {
        if (field == null) {
            return true;
        }
        if (hiddenFields.contains(field) || maskedFields.containsKey(field)) {
            return false;
        }
        return true;
    }

    public Set<String> blockedWriteFields() {
        Set<String> blocked = new LinkedHashSet<>();
        blocked.addAll(hiddenFields);
        blocked.addAll(maskedFields.keySet());
        blocked.addAll(readonlyFields);
        blocked.removeAll(writableFields);
        return Collections.unmodifiableSet(blocked);
    }

    public Set<String> blockedQueryFields() {
        Set<String> blocked = new LinkedHashSet<>(hiddenFields);
        blocked.addAll(maskedFields.keySet());
        return blocked;
    }

    @Data
    @Builder
    public static class MaskRule {
        private String field;
        private String maskRule;
        private String maskPattern;
    }
}
