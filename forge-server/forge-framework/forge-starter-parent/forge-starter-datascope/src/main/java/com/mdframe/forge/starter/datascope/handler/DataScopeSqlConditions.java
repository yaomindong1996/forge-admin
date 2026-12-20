package com.mdframe.forge.starter.datascope.handler;

import cn.hutool.core.util.StrUtil;
import com.mdframe.forge.starter.core.enums.EnableStatus;
import com.mdframe.forge.starter.datascope.context.DataScopeContext;
import com.mdframe.forge.starter.datascope.entity.SysDataScopeConfig;
import com.mdframe.forge.starter.datascope.enums.DataScopeType;
import com.mdframe.forge.starter.datascope.model.DataScopeComposition;
import com.mdframe.forge.starter.datascope.service.IDataScopeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.LongValue;
import net.sf.jsqlparser.expression.Parenthesis;
import net.sf.jsqlparser.expression.StringValue;
import net.sf.jsqlparser.expression.operators.conditional.AndExpression;
import net.sf.jsqlparser.expression.operators.conditional.OrExpression;
import net.sf.jsqlparser.expression.operators.relational.EqualsTo;
import net.sf.jsqlparser.expression.operators.relational.ExpressionList;
import net.sf.jsqlparser.expression.operators.relational.InExpression;
import net.sf.jsqlparser.expression.operators.relational.ParenthesedExpressionList;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.schema.Column;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

@Slf4j
@RequiredArgsConstructor
final class DataScopeSqlConditions {
    private static final String LOWCODE_MODULE_PREFIX = "ai:business:";
    private static final String SHARED_REGION_QUERY =
            "com.mdframe.forge.plugin.system.mapper.SysRegionMapper.listSysRegion";
    private static final Pattern SAFE_IDENTIFIER = Pattern.compile("^[A-Za-z_][A-Za-z0-9_]{0,63}$");
    private static final Pattern SAFE_BUSINESS_TYPE = Pattern.compile("^[A-Za-z][A-Za-z0-9_\\-]{0,127}$");

    private final IDataScopeService dataScopeService;

    /**
     * 构建数据权限条件表达式
     */
    Expression build(SysDataScopeConfig config, DataScopeContext context,
                     DataScopeType scopeType) {
        DataScopeComposition composition = context.getComposition();
        if (composition != null) {
            return composition.combine(type -> buildBaseCondition(config, context, type),
                    (left, right) -> new OrExpression(wrapWithParentheses(left), wrapWithParentheses(right)),
                    (left, right) -> new AndExpression(wrapWithParentheses(left), wrapWithParentheses(right)),
                    base -> applyFlowRelatedVisibility(base, config, context));
        }
        Expression base = buildBaseCondition(config, context, scopeType);
        return scopeType == DataScopeType.ALL || scopeType == DataScopeType.TENANT_ALL
                ? base : applyFlowRelatedVisibility(base, config, context);
    }

    private Expression buildBaseCondition(SysDataScopeConfig config, DataScopeContext context, DataScopeType scopeType) {
        String tableAlias = config.getTableAlias();
        String userIdColumn = config.getUserIdColumn();
        String orgIdColumn = config.getOrgIdColumn();

        return switch (scopeType) {
            case SELF -> buildColumnCondition(tableAlias, userIdColumn, context, scopeType, null);
            case ORG -> buildOrgCondition(tableAlias, orgIdColumn, context, scopeType, context.getOrgIds());
            case ORG_AND_CHILD -> buildOrgCondition(tableAlias, orgIdColumn, context, scopeType,
                    dataScopeService.getOrgAndChildIds(context.getOrgIds()));
            case CUSTOM -> buildOrgCondition(tableAlias, orgIdColumn, context, scopeType, context.getCustomOrgIds());
            case TENANT_ALL -> buildTenantCondition(config, context);
            case REGION -> buildRegionCondition(config, context);
            case ALL -> null;
            case COMBINED -> throw new IllegalStateException("组合范围须逐项生成查询条件");
        };
    }

    private Expression buildTenantCondition(SysDataScopeConfig config, DataScopeContext context) {
        // 行政区划是平台共享字典，历史配置中的租户列也不能用于这条查询。
        if (SHARED_REGION_QUERY.equals(config.getMapperMethod())) {
            return null;
        }
        if (StrUtil.isNotBlank(config.getTenantIdColumn())) {
            return buildColumnCondition(config.getTableAlias(), config.getTenantIdColumn(), context,
                    DataScopeType.TENANT_ALL, null);
        }
        log.warn("数据权限拦截器：TENANT_ALL 未配置租户字段，强制无数据: mapper={}", config.getMapperMethod());
        return buildAlwaysFalse();
    }

    private Expression buildOrgCondition(String tableAlias, String orgIdColumn, DataScopeContext context,
                                         DataScopeType scope, Collection<Long> orgIds) {
        if (orgIds == null || orgIds.isEmpty()) {
            log.warn("数据权限拦截器：用户组织范围为空，强制无数据: scope={}, userId={}", scope, context.getUserId());
            return buildAlwaysFalse();
        }
        return buildColumnCondition(tableAlias, orgIdColumn, context, scope, orgIds);
    }

    private Expression applyFlowRelatedVisibility(Expression baseCondition,
                                                  SysDataScopeConfig config,
                                                  DataScopeContext context) {
        Expression related = buildFlowRelatedCondition(config, context);
        if (related == null) {
            return baseCondition;
        }
        if (baseCondition == null || isAlwaysFalse(baseCondition)) {
            return related;
        }
        return new OrExpression(wrapWithParentheses(baseCondition), wrapWithParentheses(related));
    }

    private Expression buildFlowRelatedCondition(SysDataScopeConfig config, DataScopeContext context) {
        if (!EnableStatus.ENABLED.matches(config.getFlowRelatedVisible())) {
            return null;
        }
        if (context.getUserId() == null || context.getTenantId() == null) {
            return null;
        }
        String businessType = resolveFlowBusinessType(config);
        if (!SAFE_BUSINESS_TYPE.matcher(businessType).matches()) {
            log.warn("数据权限拦截器：流程经手可见已开启但业务类型无效 mapper={}, type={}",
                    config.getMapperMethod(), businessType);
            return null;
        }
        String recordColumn = resolveRecordIdColumn(config);
        if (!SAFE_IDENTIFIER.matcher(recordColumn).matches()) {
            log.warn("数据权限拦截器：流程经手可见主键列非法 mapper={}, column={}",
                    config.getMapperMethod(), recordColumn);
            return null;
        }
        String tableAlias = config.getTableAlias();
        if (StrUtil.isNotBlank(tableAlias) && !SAFE_IDENTIFIER.matcher(tableAlias).matches()) {
            log.warn("数据权限拦截器：流程经手可见表别名非法 mapper={}, alias={}",
                    config.getMapperMethod(), tableAlias);
            return null;
        }
        String qualifiedPk = StrUtil.isNotBlank(tableAlias) ? tableAlias + "." + recordColumn : recordColumn;
        // MySQL 的 CAST 不接受 varchar；CONCAT 在 MySQL / PostgreSQL / SQL Server 上都能得到十进制文本。
        String sql = "EXISTS (SELECT 1 FROM sys_flow_record_participant p WHERE p.tenant_id = "
                + context.getTenantId()
                + " AND p.user_id = '" + escapeSqlLiteral(String.valueOf(context.getUserId()))
                + "' AND p.business_type = '" + escapeSqlLiteral(businessType)
                + "' AND p.business_id = CONCAT(" + qualifiedPk + ", ''))";
        try {
            return CCJSqlParserUtil.parseCondExpression(sql);
        } catch (Exception e) {
            log.warn("数据权限拦截器：解析流程经手条件失败 mapper={}", config.getMapperMethod(), e);
            return null;
        }
    }

    private String resolveFlowBusinessType(SysDataScopeConfig config) {
        String configured = StrUtil.trimToNull(config.getFlowBusinessType());
        if (configured != null) {
            return configured;
        }
        String resourceCode = StrUtil.trimToNull(config.getResourceCode());
        if (resourceCode != null && resourceCode.startsWith(LOWCODE_MODULE_PREFIX)
                && resourceCode.length() > LOWCODE_MODULE_PREFIX.length()) {
            return resourceCode.substring(LOWCODE_MODULE_PREFIX.length());
        }
        return "";
    }

    private String resolveRecordIdColumn(SysDataScopeConfig config) {
        String column = StrUtil.trimToNull(config.getRecordIdColumn());
        return column == null ? "id" : column;
    }

    private boolean isAlwaysFalse(Expression expression) {
        return expression != null && "1 = 0".equals(expression.toString());
    }

    private String escapeSqlLiteral(String value) {
        return value == null ? "" : value.replace("'", "''");
    }

    /**
     * 构建字段条件（支持简单字段和复杂SQL）
     *
     * @param tableAlias   表别名
     * @param columnConfig 字段配置（可能是简单字段或 <sql>开头的复杂SQL）
     * @param context      数据权限上下文
     * @param scopeType    权限范围类型（用于判断使用哪个值）
     * @param orgIds       组织范围 ID 集合
     */
    private Expression buildColumnCondition(String tableAlias, String columnConfig, DataScopeContext context,
            DataScopeType scopeType, Collection<Long> orgIds) {
        if (StrUtil.isBlank(columnConfig)) {
            return buildAlwaysFalse();
        }

        // 检查是否为复杂SQL表达式（以 <sql> 开头）
        if (columnConfig.trim().startsWith("<sql>")) {
            // 去掉 <sql> 标签，提取真实SQL
            String sqlExpression = extractCustomSql(columnConfig);
            return buildCustomSqlCondition(sqlExpression, context);
        }

        if (orgIds != null && !orgIds.isEmpty()) {
            return buildInCondition(tableAlias, columnConfig, orgIds);
        }

        // 否则使用等值条件（用于 SELF 和 TENANT_ALL）
        // 根据权限范围类型决定使用哪个值
        Long value = switch (scopeType) {
            case SELF ->
                // 本人数据权限：使用 userId
                    context.getUserId();
            case TENANT_ALL ->
                // 租户全部数据权限：使用 tenantId
                    context.getTenantId();
            default -> {
                // 组织类范围会在调用前校验组织 ID。
                log.warn("数据权限拦截器：未预期的权限范围类型: {}", scopeType);
                yield context.getUserId();
            }
        };

        return value != null ? buildEqualsCondition(tableAlias, columnConfig, value) : buildAlwaysFalse();
    }

    /**
     * 构建自定义SQL条件表达式 支持占位符：#{userId}、#{tenantId}、#{orgIds}、#{customOrgIds}
     */
    private Expression buildCustomSqlCondition(String customSql, DataScopeContext context) {
        try {
            // 替换占位符
            String processedSql = replaceCustomSqlPlaceholders(customSql, context);

            // 解析为 Expression
            Expression expression = CCJSqlParserUtil.parseCondExpression(processedSql);

            log.debug("数据权限拦截器：自定义SQL条件 - 原始: {}", customSql);
            log.debug("数据权限拦截器：自定义SQL条件 - 处理后: {}", processedSql);

            return expression;
        } catch (Exception e) {
            log.error("数据权限拦截器：解析自定义SQL条件失败: {}", customSql, e);
            return buildAlwaysFalse();
        }
    }

    /**
     * 替换自定义SQL中的占位符
     */
    private String replaceCustomSqlPlaceholders(String sql, DataScopeContext context) {
        String result = sql;

        // 替换 #{userId}
        if (context.getUserId() != null) {
            result = result.replace("#{userId}", context.getUserId().toString());
        }

        // 替换 #{tenantId}
        if (context.getTenantId() != null) {
            result = result.replace("#{tenantId}", context.getTenantId().toString());
        }

        // 替换 #{orgIds}
        if (context.getOrgIds() != null && !context.getOrgIds().isEmpty()) {
            String orgIdsStr = context.getOrgIds().stream().map(String::valueOf)
                    .collect(java.util.stream.Collectors.joining(","));
            result = result.replace("#{orgIds}", orgIdsStr);
        } else {
            result = result.replace("#{orgIds}", "NULL");
        }

        // 替换 #{activeOrgId}
        if (context.getActiveOrgId() != null) {
            result = result.replace("#{activeOrgId}", context.getActiveOrgId().toString());
        } else {
            result = result.replace("#{activeOrgId}", "NULL");
        }

        // 替换 #{customOrgIds}
        if (context.getCustomOrgIds() != null && !context.getCustomOrgIds().isEmpty()) {
            String customOrgIdsStr = context.getCustomOrgIds().stream().map(String::valueOf)
                    .collect(java.util.stream.Collectors.joining(","));
            result = result.replace("#{customOrgIds}", customOrgIdsStr);
        } else {
            result = result.replace("#{customOrgIds}", "NULL");
        }

        // 替换 #{regionCode}
        if (context.getRegionCode() != null) {
            result = result.replace("#{regionCode}", context.getRegionCode());
        }

        // 替换 #{regionLevel}
        if (context.getRegionLevel() != null) {
            result = result.replace("#{regionLevel}", context.getRegionLevel().toString());
        }

        // 替换 #{regionAncestors}
        if (context.getRegionAncestors() != null && !context.getRegionAncestors().isEmpty()) {
            result = result.replace("#{regionAncestors}", context.getRegionAncestors());
        }

        // 替换 #{regionCodes}，供业务数据源场景避免在业务库 SQL 中引用 sys_region_code。
        if (context.getRegionCode() != null) {
            Set<String> regionCodes = dataScopeService.getRegionAndChildCodes(context.getRegionCode());
            result = result.replace("#{regionCodes}", quoteSqlStrings(regionCodes));
        } else {
            result = result.replace("#{regionCodes}", "NULL");
        }

        return result;
    }

    /**
     * 构建等值条件：column = value
     */
    private Expression buildEqualsCondition(String tableAlias, String columnName, Object value) {
        EqualsTo equalsTo = new EqualsTo();
        equalsTo.setLeftExpression(
                new Column(StrUtil.isNotBlank(tableAlias) ? tableAlias + "." + columnName : columnName));
        equalsTo.setRightExpression(new LongValue(value.toString()));
        return equalsTo;
    }

    /**
     * 构建IN条件：column IN (value1, value2, ...)
     */
    private Expression buildInCondition(String tableAlias, String columnName, Iterable<?> values) {
        InExpression inExpression = new InExpression();
        inExpression.setLeftExpression(
                new Column(StrUtil.isNotBlank(tableAlias) ? tableAlias + "." + columnName : columnName));

        java.util.List<Expression> expressions = new java.util.ArrayList<>();
        for (Object value : values) {
            expressions.add(new LongValue(value.toString()));
        }

        ExpressionList expressionList = new ExpressionList();
        expressionList.setExpressions(expressions);

        ParenthesedExpressionList parenthesedList = new ParenthesedExpressionList(expressionList);

        inExpression.setRightExpression(parenthesedList);

        return inExpression;
    }

    // =========================== 行政区划(REGION) 数据权限 ===========================

    /**
     * 构建行政区划数据权限条件
     */
    private Expression buildRegionCondition(SysDataScopeConfig config, DataScopeContext context) {
        String regionCodeColumn = config.getRegionCodeColumn();
        if (StrUtil.isBlank(regionCodeColumn)) {
            log.warn("数据权限拦截器：REGION 权限类型但 regionCodeColumn 未配置");
            return buildAlwaysFalse();
        }

        String regionCode = context.getRegionCode();
        if (StrUtil.isBlank(regionCode)) {
            log.warn("数据权限拦截器：REGION 权限类型但用户无 regionCode，强制无数据: userId={}", context.getUserId());
            return buildAlwaysFalse();
        }

        String tableAlias = config.getTableAlias();

        // 构建主表行政区划条件
        Expression orgCondition = buildRegionSimpleCondition(tableAlias, regionCodeColumn, regionCode, context);

        // 如果配置了用户表行政区划字段（JOIN 场景：同时匹配组织/用户 area_code）
        String userRegionColumn = config.getUserRegionColumn();
        String userTableAlias = config.getUserTableAlias();
        Expression userCondition = null;
        if (userRegionColumn != null && !userRegionColumn.isEmpty()) {
            userCondition = buildRegionSimpleCondition(userTableAlias, userRegionColumn, regionCode, context);
        }

        if (orgCondition != null && userCondition != null) {
            // 两者 OR 连接
            return new OrExpression(wrapWithParentheses(orgCondition), wrapWithParentheses(userCondition));
        }
        return orgCondition;
    }

    /**
     * 构建单列的行政区划条件（精确匹配 + 下级区划 IN）
     */
    private Expression buildRegionSimpleCondition(String tableAlias, String column, String regionCode, DataScopeContext context) {
        String fullColumnName = StrUtil.isNotBlank(tableAlias) ? tableAlias + "." + column : column;

        // 检查是否为复杂 SQL 模板
        if (column.trim().startsWith("<sql>")) {
            String sqlTemplate = extractCustomSql(column);
            return buildCustomSqlCondition(sqlTemplate, context);
        }

        // 简单模式：精确匹配 + 下级区划 IN（市级/区级及以下）
        Integer level = context.getRegionLevel();
        if (context.getComposition() != null || (level != null && level >= 2)) {
            return buildRegionWithChildCondition(fullColumnName, regionCode);
        }

        // 省级（level=1）在入口已被跳过，此处仅处理无 level 兜底
        return buildStringEqualsCondition(fullColumnName, regionCode);
    }

    /**
     * 构建本级和下级行政区划条件。区划编码已由数据权限服务从平台库快照解析，业务 SQL 不再引用 sys_region_code。
     */
    private Expression buildRegionWithChildCondition(String fullColumnName, String regionCode) {
        Set<String> regionCodes = dataScopeService.getRegionAndChildCodes(regionCode);
        if (regionCodes == null || regionCodes.isEmpty() || regionCodes.size() == 1) {
            return buildStringEqualsCondition(fullColumnName, regionCode);
        }
        return buildStringInCondition(fullColumnName, regionCodes);
    }

    /**
     * 构建恒假条件 1=0（用于用户无可用数据范围时的安全兜底）
     */
    private Expression buildAlwaysFalse() {
        EqualsTo eq = new EqualsTo();
        eq.setLeftExpression(new LongValue(1));
        eq.setRightExpression(new LongValue(0));
        return eq;
    }

    /**
     * 用括号包裹表达式（用于 OR 连接时避免优先级问题）
     */
    static Expression wrapWithParentheses(Expression expression) {
        if (expression instanceof Parenthesis) {
            return expression;
        }
        Parenthesis p = new Parenthesis();
        p.setExpression(expression);
        return p;
    }

    private String extractCustomSql(String columnConfig) {
        String sqlExpression = columnConfig.trim().substring(5).trim();
        if (sqlExpression.endsWith("</sql>")) {
            sqlExpression = sqlExpression.substring(0, sqlExpression.length() - 6).trim();
        }
        return sqlExpression;
    }

    private Expression buildStringEqualsCondition(String fullColumnName, String value) {
        EqualsTo eq = new EqualsTo();
        eq.setLeftExpression(new Column(fullColumnName));
        eq.setRightExpression(new StringValue(value));
        return eq;
    }

    private Expression buildStringInCondition(String fullColumnName, Iterable<String> values) {
        InExpression inExpression = new InExpression();
        inExpression.setLeftExpression(new Column(fullColumnName));

        List<Expression> expressions = new ArrayList<>();
        for (String value : values) {
            if (StrUtil.isNotBlank(value)) {
                expressions.add(new StringValue(value));
            }
        }
        if (expressions.size() == 1 && expressions.get(0) instanceof StringValue stringValue) {
            return buildStringEqualsCondition(fullColumnName, stringValue.getValue());
        }

        ExpressionList expressionList = new ExpressionList();
        expressionList.setExpressions(expressions);
        inExpression.setRightExpression(new ParenthesedExpressionList(expressionList));
        return inExpression;
    }

    private String quoteSqlStrings(Set<String> values) {
        if (values == null || values.isEmpty()) {
            return "NULL";
        }
        return values.stream()
                .filter(StrUtil::isNotBlank)
                .map(value -> "'" + value.replace("'", "''") + "'")
                .collect(java.util.stream.Collectors.joining(","));
    }
}
