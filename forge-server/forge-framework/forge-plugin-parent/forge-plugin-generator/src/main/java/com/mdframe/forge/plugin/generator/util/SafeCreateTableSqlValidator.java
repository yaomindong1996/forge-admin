package com.mdframe.forge.plugin.generator.util;

import com.mdframe.forge.starter.core.exception.BusinessException;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.statement.Statement;
import net.sf.jsqlparser.statement.Statements;
import net.sf.jsqlparser.statement.create.table.CreateTable;
import org.apache.commons.lang3.StringUtils;

import java.util.Locale;

/**
 * 受控建表 DDL 校验：仅允许单条、无注释拼接、非查询型 CREATE TABLE 语句。
 */
public final class SafeCreateTableSqlValidator {

    private static final int MAX_SQL_LENGTH = 100_000;

    private SafeCreateTableSqlValidator() {
    }

    public static String validate(String sql) {
        String trimmed = requireCreateTableSql(sql);
        rejectCommentsAndMultiStatement(trimmed);
        rejectUnsafeCreateTable(parseSingleCreateTable(trimmed));
        return trimmed;
    }

    private static String requireCreateTableSql(String sql) {
        if (StringUtils.isBlank(sql)) {
            throw new BusinessException("SQL 不能为空");
        }
        String trimmed = sql.trim();
        if (trimmed.length() > MAX_SQL_LENGTH) {
            throw new BusinessException("建表 SQL 长度超出限制");
        }
        String upper = trimmed.toUpperCase(Locale.ROOT);
        if (!upper.startsWith("CREATE TABLE") && !upper.startsWith("CREATE TEMPORARY TABLE")) {
            throw new BusinessException("仅允许执行 CREATE TABLE 语句");
        }
        return trimmed;
    }

    private static void rejectCommentsAndMultiStatement(String sql) {
        if (sql.contains(";") || sql.contains("--") || sql.contains("/*")
                || sql.contains("*/") || sql.contains("#") || sql.indexOf('\0') >= 0) {
            throw new BusinessException("建表 SQL 不允许包含多语句或注释");
        }
    }

    private static CreateTable parseSingleCreateTable(String sql) {
        Statements statements;
        try {
            statements = CCJSqlParserUtil.parseStatements(sql);
        } catch (Exception exception) {
            throw new BusinessException("建表 SQL 解析失败");
        }
        if (statements == null || statements.size() != 1) {
            throw new BusinessException("仅允许执行单条 CREATE TABLE 语句");
        }
        Statement statement = statements.get(0);
        if (!(statement instanceof CreateTable createTable)) {
            throw new BusinessException("仅允许执行 CREATE TABLE 语句");
        }
        return createTable;
    }

    private static void rejectUnsafeCreateTable(CreateTable createTable) {
        if (createTable.getSelect() != null || createTable.getLikeTable() != null || createTable.isOrReplace()) {
            throw new BusinessException("不允许查询型建表或覆盖建表");
        }
        if (createTable.getTable() == null || StringUtils.isBlank(createTable.getTable().getName())) {
            throw new BusinessException("建表语句缺少表名");
        }
        if (StringUtils.isNotBlank(createTable.getTable().getSchemaName())) {
            throw new BusinessException("建表语句不允许指定库名");
        }
    }
}
