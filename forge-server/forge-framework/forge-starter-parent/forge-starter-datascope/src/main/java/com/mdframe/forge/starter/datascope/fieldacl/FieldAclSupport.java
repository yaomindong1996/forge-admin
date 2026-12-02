package com.mdframe.forge.starter.datascope.fieldacl;

import cn.hutool.core.util.StrUtil;
import com.mdframe.forge.starter.datascope.model.FieldAclDecision;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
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
            removeIgnoreCase(row, field);
        }
        BiFunction<Object, FieldAclDecision.MaskRule, Object> effectiveMasker =
                masker == null ? FieldAclSupport::defaultMask : masker;
        for (Map.Entry<String, FieldAclDecision.MaskRule> entry : decision.getMaskedFields().entrySet()) {
            String key = findKey(row, entry.getKey());
            if (key == null) {
                continue;
            }
            Object value = row.get(key);
            if (value == null) {
                continue;
            }
            row.put(key, effectiveMasker.apply(value, entry.getValue()));
        }
    }

    /**
     * 从写入 payload 中剔除无编辑权限字段（含 HIDE/MASK/只读）。
     */
    public static void stripWriteMap(Map<String, Object> data, FieldAclDecision decision) {
        if (data == null || data.isEmpty() || decision == null) {
            return;
        }
        Set<String> blocked = decision.blockedWriteFields();
        if (blocked.isEmpty()) {
            // 受限字段未授权编辑时 writable 为空也不代表开放；仅剔除明确受限且不可写的
            for (String field : decision.getHiddenFields()) {
                removeIgnoreCase(data, field);
            }
            for (String field : decision.getMaskedFields().keySet()) {
                removeIgnoreCase(data, field);
            }
            for (String field : decision.getReadonlyFields()) {
                if (!decision.getWritableFields().contains(field)) {
                    removeIgnoreCase(data, field);
                }
            }
            return;
        }
        for (String field : blocked) {
            removeIgnoreCase(data, field);
        }
    }

    public static Object applyReadBean(Object bean, FieldAclDecision decision) {
        return applyReadBean(bean, decision, FieldAclSupport::defaultMask);
    }

    @SuppressWarnings("unchecked")
    public static Object applyReadBean(Object bean,
                                       FieldAclDecision decision,
                                       BiFunction<Object, FieldAclDecision.MaskRule, Object> masker) {
        if (bean == null || decision == null) {
            return bean;
        }
        if (bean instanceof Map<?, ?> map) {
            Map<String, Object> casted = (Map<String, Object>) map;
            applyReadMap(casted, decision, masker);
            return casted;
        }
        if (bean instanceof Collection<?> collection) {
            for (Object item : collection) {
                applyReadBean(item, decision, masker);
            }
            return bean;
        }
        Class<?> type = bean.getClass();
        if (isJdkType(type)) {
            return bean;
        }
        // MyBatis-Plus Page / 常见分页包装：递归 records
        try {
            Field recordsField = findField(type, "records");
            if (recordsField != null) {
                recordsField.setAccessible(true);
                Object records = recordsField.get(bean);
                applyReadBean(records, decision, masker);
            }
        } catch (Exception ignored) {
            // ignore
        }
        for (Field field : type.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers()) || Modifier.isFinal(field.getModifiers())) {
                continue;
            }
            String name = field.getName();
            try {
                field.setAccessible(true);
                if (decision.isHidden(name)) {
                    field.set(bean, null);
                    continue;
                }
                FieldAclDecision.MaskRule rule = decision.getMaskedFields().get(name);
                if (rule != null) {
                    Object value = field.get(bean);
                    if (value != null) {
                        field.set(bean, masker == null ? defaultMask(value, rule) : masker.apply(value, rule));
                    }
                }
            } catch (Exception ignored) {
                // best-effort on reflective beans
            }
        }
        return bean;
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

    private static void removeIgnoreCase(Map<String, Object> row, String field) {
        String key = findKey(row, field);
        if (key != null) {
            row.remove(key);
        }
    }

    private static String findKey(Map<String, Object> row, String field) {
        if (row.containsKey(field)) {
            return field;
        }
        for (String key : row.keySet()) {
            if (key != null && key.equalsIgnoreCase(field)) {
                return key;
            }
        }
        // snake_case fallback
        String snake = camelToSnake(field);
        if (row.containsKey(snake)) {
            return snake;
        }
        return null;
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

    private static boolean isJdkType(Class<?> type) {
        return type.isPrimitive()
                || type.getName().startsWith("java.")
                || type.getName().startsWith("javax.")
                || type.isEnum()
                || type.isArray();
    }

    private static Field findField(Class<?> type, String name) {
        Class<?> current = type;
        while (current != null && current != Object.class) {
            try {
                return current.getDeclaredField(name);
            } catch (NoSuchFieldException ignored) {
                current = current.getSuperclass();
            }
        }
        return null;
    }
}
