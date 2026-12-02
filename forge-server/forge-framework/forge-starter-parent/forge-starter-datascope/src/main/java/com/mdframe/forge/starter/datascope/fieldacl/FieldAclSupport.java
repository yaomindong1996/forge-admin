package com.mdframe.forge.starter.datascope.fieldacl;

import cn.hutool.core.util.StrUtil;
import com.mdframe.forge.starter.core.exception.BusinessException;
import com.mdframe.forge.starter.datascope.model.FieldAclDecision;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;

/**
 * 字段 ACL 读写应用工具：HIDE 删除 / MASK 打码 / 写白名单剔除。
 */
public final class FieldAclSupport {

    private FieldAclSupport() {
    }

    public static void applyReadMaps(List<Map<String, Object>> rows, FieldAclDecision decision) {
        applyReadMaps(rows, decision, FieldAclSupport::defaultMask);
    }

    public static void applyReadMaps(List<Map<String, Object>> rows,
                                     FieldAclDecision decision,
                                     BiFunction<Object, FieldAclDecision.MaskRule, Object> masker) {
        if (rows == null || rows.isEmpty() || decision == null) {
            return;
        }
        BiFunction<Object, FieldAclDecision.MaskRule, Object> effectiveMasker =
                masker == null ? FieldAclSupport::defaultMask : masker;
        for (Map<String, Object> row : rows) {
            applyReadMap(row, decision, effectiveMasker);
        }
    }

    public static void applyReadMap(Map<String, Object> row, FieldAclDecision decision) {
        applyReadMap(row, decision, FieldAclSupport::defaultMask);
    }

    public static void applyReadMap(Map<String, Object> row,
                                    FieldAclDecision decision,
                                    BiFunction<Object, FieldAclDecision.MaskRule, Object> masker) {
        if (row == null || row.isEmpty() || decision == null) {
            return;
        }
        for (String field : decision.getHiddenFields()) {
            row.keySet().removeIf(key -> matchesKey(key, field));
        }
        BiFunction<Object, FieldAclDecision.MaskRule, Object> effectiveMasker =
                masker == null ? FieldAclSupport::defaultMask : masker;
        for (Map.Entry<String, FieldAclDecision.MaskRule> entry : decision.getMaskedFields().entrySet()) {
            row.replaceAll((key, value) -> matchesKey(key, entry.getKey()) && value != null
                    ? effectiveMasker.apply(value, entry.getValue()) : value);
        }
    }

    /**
     * 从写入 payload 中剔除无编辑权限字段（含 HIDE/MASK/只读）。
     */
    public static void stripWriteMap(Map<String, Object> data, FieldAclDecision decision) {
        if (data == null || data.isEmpty() || decision == null) {
            return;
        }
        stripWritePayload(data, decision.blockedWriteFields());
    }

    public static boolean stripWritePayload(Object payload, Set<String> blocked) {
        if (payload instanceof Map<?, ?> map) {
            return map.keySet().removeIf(key -> key instanceof String name
                    && blocked.stream().anyMatch(field -> matchesKey(name, field)));
        }
        boolean changed = false;
        if (payload instanceof Collection<?> collection) {
            for (Object item : collection) {
                changed |= stripWritePayload(item, blocked);
            }
        }
        return changed;
    }

    @SuppressWarnings("unchecked")
    public static void applyReadPayload(Object payload, FieldAclDecision decision, Map<String, List<String>> aliases) {
        if (payload instanceof Map<?, ?> map) {
            if (map.get("records") instanceof Collection<?> records) {
                applyReadPayload(records, decision, aliases);
            }
            Map<String, Object> row = (Map<String, Object>) map;
            removeProtectedReadAliases(row, decision, aliases);
            applyReadMap(row, decision);
        } else if (payload instanceof Collection<?> collection) {
            for (Object row : collection) {
                applyReadPayload(row, decision, aliases);
            }
        }
    }

    public static void removeProtectedReadAliases(Map<String, Object> row, FieldAclDecision decision,
                                                  Map<String, List<String>> aliases) {
        aliases.forEach((field, outputs) -> {
            if (!decision.canViewClear(field)) {
                row.keySet().removeIf(key -> !matchesKey(key, field)
                        && outputs.stream().anyMatch(alias -> matchesKey(key, alias)));
            }
        });
    }

    public static Object defaultMask(Object value, FieldAclDecision.MaskRule rule) {
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value);
        if (StrUtil.isBlank(text)) {
            return text;
        }
        String maskRule = rule == null ? "ALL_STAR" : StrUtil.blankToDefault(rule.getMaskRule(), "ALL_STAR")
                .trim().toUpperCase(Locale.ROOT);
        String pattern = rule == null ? null : rule.getMaskPattern();
        return switch (maskRule) {
            case "CUSTOM" -> StrUtil.blankToDefault(pattern, "****");
            case "PHONE" -> maskKeep(text, 3, 4);
            case "ID_CARD" -> maskKeep(text, 4, 4);
            case "BANK_CARD" -> maskKeep(text, 4, 4);
            case "EMAIL" -> maskEmail(text);
            case "NAME" -> maskName(text);
            default -> "****";
        };
    }

    public static Map<String, Object> toEffectivePayload(FieldAclDecision decision) {
        Map<String, Object> payload = new LinkedHashMap<>();
        if (decision == null) {
            payload.put("hiddenFields", List.of());
            payload.put("maskedFields", List.of());
            payload.put("readonlyFields", List.of());
            payload.put("writableFields", List.of());
            return payload;
        }
        payload.put("hiddenFields", List.copyOf(decision.getHiddenFields()));
        payload.put("maskedFields", decision.getMaskedFields().values().stream().map(rule -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("field", rule.getField());
            item.put("maskRule", rule.getMaskRule());
            item.put("maskPattern", rule.getMaskPattern());
            return item;
        }).toList());
        payload.put("readonlyFields", List.copyOf(decision.getReadonlyFields()));
        payload.put("writableFields", List.copyOf(decision.getWritableFields()));
        payload.put("clearViewFields", List.copyOf(decision.getClearViewFields()));
        return payload;
    }

    private static String maskKeep(String text, int prefix, int suffix) {
        int len = text.length();
        if (len <= prefix + suffix) {
            return "****";
        }
        StringBuilder sb = new StringBuilder();
        sb.append(text, 0, prefix);
        for (int i = 0; i < len - prefix - suffix; i++) {
            sb.append('*');
        }
        sb.append(text, len - suffix, len);
        return sb.toString();
    }

    private static String maskEmail(String text) {
        int at = text.indexOf('@');
        if (at <= 1) {
            return "****";
        }
        return text.charAt(0) + "****" + text.substring(at);
    }

    private static String maskName(String text) {
        if (text.length() == 1) {
            return "*";
        }
        return text.charAt(0) + "*".repeat(Math.max(1, text.length() - 1));
    }

    public static boolean matchesKey(String key, String field) {
        return key != null && field != null
                && (key.equalsIgnoreCase(field) || key.equalsIgnoreCase(camelToSnake(field)));
    }

    public static void assertReadableQueryFields(Collection<String> fields, Set<String> blockedFields) {
        for (String field : fields) {
            if (blockedFields.stream().anyMatch(blocked -> matchesKey(field, blocked))) {
                throw new BusinessException(403, "当前角色不能按该字段查询或排序");
            }
        }
    }

    private static String camelToSnake(String input) {
        if (StrUtil.isBlank(input)) {
            return input;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (Character.isUpperCase(c)) {
                if (i > 0) {
                    sb.append('_');
                }
                sb.append(Character.toLowerCase(c));
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

}
