package com.mdframe.forge.plugin.data.support;

import lombok.extern.slf4j.Slf4j;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.statement.Statement;
import net.sf.jsqlparser.statement.Statements;
import net.sf.jsqlparser.statement.select.Select;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.regex.Pattern;

@Slf4j
@Component
public class SqlSafetyValidator {

    private static final Pattern NAMED_PARAM_PATTERN = Pattern.compile(":([a-zA-Z_][a-zA-Z0-9_]*)");

    public void validate(String sql) {
        String withoutScopePlaceholder = requireSingleStatementSql(sql);
        parseSingleSelect(withoutScopePlaceholder);
        rejectDangerousSelectTargets(withoutScopePlaceholder);
    }

    public boolean isSafe(String sql) {
        try {
            validate(sql);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private String requireSingleStatementSql(String sql) {
        if (sql == null || sql.trim().isEmpty()) {
            throw new IllegalArgumentException("SQL不能为空");
        }
        String withoutScopePlaceholder = sql.trim().replace("/*DATA_SCOPE*/", " ");
        if (containsForbiddenSqlSyntax(withoutScopePlaceholder)) {
            log.warn("SQL contains multiple statements or comments");
            throw new IllegalArgumentException("SQL仅允许单条查询语句");
        }
        return withoutScopePlaceholder;
    }

    private boolean containsForbiddenSqlSyntax(String sql) {
        return sql.contains(";")
                || sql.contains("--")
                || sql.contains("/*")
                || sql.contains("*/")
                || sql.contains("#")
                || sql.indexOf('\0') >= 0;
    }

    private void parseSingleSelect(String sql) {
        String parsableSql = NAMED_PARAM_PATTERN.matcher(sql).replaceAll("?");
        Statements statements;
        try {
            statements = CCJSqlParserUtil.parseStatements(parsableSql);
        } catch (Exception exception) {
            log.warn("SQL parse failed");
            throw new IllegalArgumentException("SQL仅允许单条查询语句");
        }
        if (statements == null || statements.size() != 1) {
            throw new IllegalArgumentException("SQL仅允许单条查询语句");
        }
        Statement statement = statements.get(0);
        if (!(statement instanceof Select)) {
            throw new IllegalArgumentException("SQL仅允许SELECT或WITH查询语句");
        }
    }

    private void rejectDangerousSelectTargets(String sql) {
        String normalized = sql.toUpperCase(Locale.ROOT);
        if (normalized.contains("INTO OUTFILE") || normalized.contains("INTO DUMPFILE")
                || normalized.contains("LOAD_FILE")) {
            throw new IllegalArgumentException("SQL包含不允许的危险函数");
        }
    }
}
