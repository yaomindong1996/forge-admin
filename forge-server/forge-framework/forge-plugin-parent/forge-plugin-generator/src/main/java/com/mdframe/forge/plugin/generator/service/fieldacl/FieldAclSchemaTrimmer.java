package com.mdframe.forge.plugin.generator.service.fieldacl;

import com.mdframe.forge.starter.datascope.model.FieldAclDecision;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 按字段 ACL 裁剪低代码 schema，并生成 AiForm fieldPermissions。
 */
public final class FieldAclSchemaTrimmer {

    private FieldAclSchemaTrimmer() {
    }

    public static Object trimSearchSchema(Object schema, FieldAclDecision decision) {
        if (!(schema instanceof Collection<?> fields) || decision == null
                || decision.getHiddenFields().isEmpty() && decision.getMaskedFields().isEmpty()) {
            return schema;
        }
        return fields.stream()
                .filter(node -> !(node instanceof Map<?, ?> field)
                        || decision.canViewClear(firstText(field, "field", "prop", "dataIndex", "key", "name")))
                .toList();
    }

    public static Object trimSchema(Object schema, FieldAclDecision decision) {
        if (!(schema instanceof Collection<?> collection) || decision == null) {
            return schema;
        }
        Set<String> hidden = decision.getHiddenFields();
        if (hidden.isEmpty() && decision.getMaskedFields().isEmpty() && decision.getReadonlyFields().isEmpty()) {
            return schema;
        }
        List<Object> result = new ArrayList<>();
        for (Object node : collection) {
            if (!(node instanceof Map<?, ?> mapNode)) {
                result.add(node);
                continue;
            }
            String field = firstText(mapNode, "field", "prop", "dataIndex", "key", "name");
            if (decision.isHidden(field)) {
                continue;
            }
            Map<String, Object> copy = new LinkedHashMap<>();
            mapNode.forEach((key, value) -> {
                if (key != null) {
                    copy.put(String.valueOf(key), value);
                }
            });
            applyFieldFlags(copy, field, decision);
            result.add(copy);
        }
        return result;
    }

    private static void applyFieldFlags(Map<String, Object> node, String field, FieldAclDecision decision) {
        if (field == null || !decision.isMasked(field) && !decision.getReadonlyFields().contains(field)) {
            return;
        }
        node.put("readonly", true);
        node.put("disabled", true);
        if (decision.isMasked(field)) {
            node.put("fieldAclMasked", true);
        }
    }

    public static List<Map<String, Object>> toFieldPermissions(FieldAclDecision decision) {
        List<Map<String, Object>> list = new ArrayList<>();
        if (decision == null) {
            return list;
        }
        for (String field : decision.getHiddenFields()) {
            list.add(permission(field, false, false));
        }
        for (String field : decision.getMaskedFields().keySet()) {
            list.add(permission(field, true, false));
        }
        for (String field : decision.getReadonlyFields()) {
            if (!decision.getHiddenFields().contains(field)
                    && !decision.getMaskedFields().containsKey(field)
                    && !decision.getWritableFields().contains(field)) {
                list.add(permission(field, true, false));
            }
        }
        for (String field : decision.getWritableFields()) {
            list.add(permission(field, true, true));
        }
        return list;
    }

    private static Map<String, Object> permission(String field, boolean readable, boolean writable) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("field", field);
        item.put("readable", readable);
        item.put("visible", readable);
        item.put("writable", writable);
        item.put("editable", writable);
        return item;
    }

    private static String firstText(Map<?, ?> node, String... keys) {
        for (String key : keys) {
            Object value = node.get(key);
            if (value == null) {
                for (Map.Entry<?, ?> entry : node.entrySet()) {
                    if (entry.getKey() != null
                            && String.valueOf(entry.getKey()).equalsIgnoreCase(key)) {
                        value = entry.getValue();
                        break;
                    }
                }
            }
            if (value != null && String.valueOf(value).trim().length() > 0) {
                return String.valueOf(value).trim();
            }
        }
        return null;
    }

    public static boolean matchesField(String field, Set<String> fields) {
        if (field == null || fields == null || fields.isEmpty()) {
            return false;
        }
        if (fields.contains(field)) {
            return true;
        }
        String lower = field.toLowerCase(Locale.ROOT);
        for (String item : fields) {
            if (item != null && item.equalsIgnoreCase(lower)) {
                return true;
            }
        }
        return false;
    }
}
