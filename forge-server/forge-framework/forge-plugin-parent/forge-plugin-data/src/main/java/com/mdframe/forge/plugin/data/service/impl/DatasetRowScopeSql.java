package com.mdframe.forge.plugin.data.service.impl;

import com.mdframe.forge.plugin.data.support.DataDatasetRowScopeCondition;
import com.mdframe.forge.plugin.data.support.DbDialect;
import com.mdframe.forge.starter.core.exception.BusinessException;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

record DatasetRowScopeSql(DbDialect dialect, boolean validateColumnReference) {
    private static final String IDENTIFIER = "[\\p{L}_][\\p{L}\\p{N}_$]*";
    private static final Pattern COLUMN_REFERENCE = Pattern.compile(IDENTIFIER + "(?:\\." + IDENTIFIER + ")*");

    Predicate equal(String column, String label, String name, Object value) {
        String resolved = resolveColumn(column, label);
        return value == null ? Predicate.denyAll()
                : new Predicate(resolved + " = :" + name, Map.of(name, value));
    }

    Predicate in(String column, String label, String name, Iterable<?> values) {
        String resolved = resolveColumn(column, label);
        Set<Object> uniqueValues = new LinkedHashSet<>();
        if (values != null) {
            values.forEach(uniqueValues::add);
            uniqueValues.remove(null);
        }
        if (uniqueValues.isEmpty()) {
            return Predicate.denyAll();
        }
        Map<String, Object> params = new LinkedHashMap<>();
        for (Object value : uniqueValues) {
            params.put(name + params.size(), value);
        }
        String placeholders = params.keySet().stream().map(key -> ":" + key).collect(Collectors.joining(", "));
        return new Predicate(resolved + " IN (" + placeholders + ")", params);
    }

    private String resolveColumn(String column, String label) {
        requireColumn(column, label);
        String value = column.trim();
        if (validateColumnReference) {
            if (!COLUMN_REFERENCE.matcher(value).matches()) {
                throw new BusinessException("数据集行权限的" + label + "应为列名或表别名加列名");
            }
            return Arrays.stream(value.split("\\.")).map(dialect::quoteIdentifier).collect(Collectors.joining("."));
        }
        if (value.contains(".") || value.contains("(") || value.contains(")") || value.contains("`")
                || value.contains("\"") || value.contains(" ")) {
            return value;
        }
        return dialect.quoteIdentifier(value);
    }

    static void requireColumn(String column, String label) {
        if (column == null || column.isBlank()) {
            throw new BusinessException("数据集行权限已启用，但未配置" + label);
        }
    }

    record Predicate(String sql, Map<String, Object> params) {
        static Predicate denyAll() {
            return new Predicate("1 = 0", Map.of());
        }

        static DataDatasetRowScopeCondition condition(Predicate predicate) {
            return predicate == null ? DataDatasetRowScopeCondition.disabled()
                    : DataDatasetRowScopeCondition.of("AND " + predicate.sql(), predicate.params());
        }

        static Predicate and(Predicate left, Predicate right) {
            return right == null ? left : join(left, right, "AND");
        }

        static Predicate or(Predicate left, Predicate right) {
            return join(left, right, "OR");
        }

        private static Predicate join(Predicate left, Predicate right, String operator) {
            Map<String, Object> parameters = new LinkedHashMap<>(left.params);
            right.params.forEach((key, value) -> {
                Object existing = parameters.putIfAbsent(key, value);
                if (existing != null && !Objects.equals(existing, value)) {
                    throw new IllegalStateException("数据集行权限参数命名冲突");
                }
            });
            return new Predicate("((" + left.sql + ") " + operator + " (" + right.sql + "))", parameters);
        }
    }
}
