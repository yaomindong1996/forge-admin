package com.mdframe.forge.plugin.generator.service.lowcode.runtime;

import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 复用独立建索引和列注释的方言 DDL。各方言负责标识符及特有的 SQL 语法。
 */
abstract class AbstractRuntimeDatabaseDialect implements RuntimeDatabaseDialect {

    protected static final String IMPORT_COLUMNS_WITH_PRIMARY_KEY = """
            FROM information_schema.columns c
            LEFT JOIN information_schema.table_constraints tc
              ON tc.table_schema = c.table_schema
             AND tc.table_name = c.table_name
             AND tc.constraint_type = 'PRIMARY KEY'
            LEFT JOIN information_schema.key_column_usage kcu
              ON kcu.table_schema = tc.table_schema
             AND kcu.table_name = tc.table_name
             AND kcu.constraint_name = tc.constraint_name
             AND kcu.column_name = c.column_name
            """;

    private static final Set<String> NUMERIC_DEFAULT_TYPES = Set.of(
            "int", "bigint", "smallint", "decimal", "double", "float", "numeric");

    protected abstract String normalizeObjectName(String value);

    protected String createTablePrefix() {
        return "CREATE TABLE ";
    }

    protected String tableCommentSql(String tableName, String comment) {
        return "COMMENT ON TABLE " + ddlIdentifier(tableName) + " IS '" + escapeSqlComment(comment) + "'";
    }

    protected String columnCommentSql(String tableName, String columnName, String comment) {
        return "COMMENT ON COLUMN " + ddlIdentifier(tableName) + "."
                + ddlIdentifier(columnName) + " IS '" + escapeSqlComment(comment) + "'";
    }

    @Override
    public String primaryKeyConstraint(String tableName, String columnName) {
        return "CONSTRAINT " + ddlIdentifier(normalizeObjectName("pk_" + tableName))
                + " PRIMARY KEY (" + ddlIdentifier(columnName) + ")";
    }

    @Override
    public String inlineIndexDefinition(IndexDefinition index) {
        return null;
    }

    @Override
    public String createTableSql(String tableName, List<String> definitions, String tableComment) {
        return createTablePrefix() + ddlIdentifier(tableName) + " (\n  "
                + String.join(",\n  ", definitions) + "\n)";
    }

    @Override
    public List<String> afterCreateTableSql(String tableName, String tableComment,
                                            List<DdlColumn> columns, List<IndexDefinition> indexes) {
        List<String> statements = new ArrayList<>();
        if (StringUtils.isNotBlank(tableComment)) {
            statements.add(tableCommentSql(tableName, tableComment));
        }
        for (DdlColumn column : columns) {
            statements.addAll(afterAddColumnSql(tableName, column));
        }
        for (IndexDefinition index : indexes) {
            statements.add(addIndexSql(tableName, index));
        }
        return statements;
    }

    @Override
    public List<String> afterAddColumnSql(String tableName, DdlColumn column) {
        if (StringUtils.isBlank(column.comment())) {
            return List.of();
        }
        return List.of(columnCommentSql(tableName, column.columnName(), column.comment()));
    }

    @Override
    public String addIndexSql(String tableName, IndexDefinition index) {
        String columns = index.columns().stream().map(this::ddlIdentifier).collect(Collectors.joining(", "));
        return "CREATE " + (index.unique() ? "UNIQUE " : "") + "INDEX "
                + ddlIdentifier(normalizeObjectName(index.indexName())) + " ON "
                + ddlIdentifier(tableName) + " (" + columns + ")";
    }

    protected String defaultLiteral(DdlColumn column) {
        Object normalized = SqlStoredDefaultNormalizer.prepareForDdl(column.defaultValue());
        if (normalized == null) {
            return "NULL";
        }
        String value = normalized.toString().trim();
        String type = SqlStoredDefaultNormalizer.normalizeTypeAlias(column.sqlType());
        if (SqlStoredDefaultNormalizer.isExpressionDefault(value) || isNumericDefaultType(type)
                || normalized instanceof Number) {
            return value;
        }
        return quoteStringDefault(value);
    }

    protected boolean isNumericDefaultType(String type) {
        return NUMERIC_DEFAULT_TYPES.contains(type);
    }

    protected String quoteStringDefault(String value) {
        return "'" + escapeSqlComment(value) + "'";
    }

    protected final String escapeSqlComment(String value) {
        return StringUtils.defaultString(value).replace("'", "''");
    }
}
