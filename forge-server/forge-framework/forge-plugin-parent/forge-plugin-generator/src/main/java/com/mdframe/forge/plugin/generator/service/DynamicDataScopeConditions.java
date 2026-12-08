package com.mdframe.forge.plugin.generator.service;

import com.mdframe.forge.plugin.generator.dto.lowcode.LowcodePolicySchema;
import com.mdframe.forge.plugin.generator.service.DynamicCrudRepository.SqlCondition;
import com.mdframe.forge.starter.core.exception.BusinessException;
import com.mdframe.forge.starter.datascope.context.DataScopeContext;
import com.mdframe.forge.starter.datascope.enums.DataScopeType;
import com.mdframe.forge.starter.datascope.service.IDataScopeService;
import org.apache.commons.lang3.StringUtils;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

record DynamicDataScopeConditions(IDataScopeService dataScopeService, DynamicCrudRepository repository,
                                  String tableName, String tableAlias, LowcodePolicySchema policies,
                                  DataScopeContext context) {
    private static final String DS_USER_ID = "__dsUserId";
    private static final String DS_TENANT_ID = "__dsTenantId";
    private static final String DS_ORG_IDS = "__dsOrgIds";
    private static final String DS_REGION_CODE = "__dsRegionCode";
    private static final String DS_REGION_CODES = "__dsRegionCodes";

    SqlCondition build(DataScopeType type) {
        return switch (type) {
            case SELF -> equalsCondition(policies.getUserColumn(), "本人数据权限字段", DS_USER_ID, context.getUserId());
            case ORG -> orgCondition(type, context.getOrgIds());
            case ORG_AND_CHILD -> orgCondition(type, dataScopeService.getOrgAndChildIds(context.getOrgIds()));
            case CUSTOM -> orgCondition(type, context.getCustomOrgIds());
            case TENANT_ALL -> equalsCondition(policies.getTenantColumn(), "租户数据权限字段", DS_TENANT_ID, context.getTenantId());
            case REGION -> regionCondition();
            case ALL -> null;
            case COMBINED -> throw new IllegalStateException("组合范围须逐项生成查询条件");
        };
    }

    private SqlCondition equalsCondition(String field, String label, String parameter, Long id) {
        String column = requireColumn(field, label);
        return id == null ? denyAll() : new SqlCondition(column + " = :" + parameter, Map.of(parameter, id));
    }

    private SqlCondition orgCondition(DataScopeType type, Collection<Long> orgIds) {
        String column = requireColumn(policies.getOrgColumn(), "组织数据权限字段");
        String parameter = context.getComposition() == null ? DS_ORG_IDS : DS_ORG_IDS + "_" + type.name();
        return orgIds == null || orgIds.isEmpty() ? denyAll()
                : new SqlCondition(column + " IN (:" + parameter + ")", Map.of(parameter, orgIds));
    }

    private SqlCondition regionCondition() {
        if (StringUtils.isBlank(context.getRegionCode())) {
            throw new BusinessException("当前用户缺少行政区划编码，无法执行行政区划数据权限");
        }
        String column = requireColumn(policies.getRegionColumn(), "行政区划数据权限字段");
        if (context.getComposition() != null) {
            return new SqlCondition(column + " IN (:" + DS_REGION_CODES + ")",
                    Map.of(DS_REGION_CODES, regionCodes(dataScopeService, context.getRegionCode())));
        }
        String sql = column + " = :" + DS_REGION_CODE + " OR " + column
                + " IN (SELECT code FROM sys_region_code WHERE parent_code = :" + DS_REGION_CODE + ")";
        return new SqlCondition(sql, Map.of(DS_REGION_CODE, context.getRegionCode()));
    }

    static Set<String> regionCodes(IDataScopeService service, String regionCode) {
        if (StringUtils.isBlank(regionCode)) {
            return Set.of();
        }
        Set<String> codes = service.getRegionAndChildCodes(regionCode);
        return codes == null || codes.isEmpty() ? Set.of(regionCode) : codes;
    }

    static SqlCondition and(SqlCondition left, SqlCondition right) {
        return join(left, right, "AND");
    }

    static SqlCondition or(SqlCondition left, SqlCondition right) {
        return join(left, right, "OR");
    }

    private static SqlCondition join(SqlCondition left, SqlCondition right, String operator) {
        Map<String, Object> parameters = new LinkedHashMap<>(left.params());
        parameters.putAll(right.params());
        return new SqlCondition("((" + left.sql() + ") " + operator + " (" + right.sql() + "))", parameters);
    }

    private SqlCondition denyAll() {
        return new SqlCondition("1 = 0", Map.of());
    }

    private String requireColumn(String columnName, String label) {
        if (StringUtils.isBlank(columnName)) {
            throw new BusinessException("FOLLOW_SYSTEM 策略缺少" + label + "映射");
        }
        repository.validateIdentifier(columnName);
        if (!repository.getTableColumns(tableName).contains(columnName)) {
            throw new BusinessException("FOLLOW_SYSTEM 策略" + label + "不存在: " + columnName);
        }
        return qualify(tableAlias, columnName);
    }

    static String qualify(String tableAlias, String columnName) {
        return StringUtils.isBlank(tableAlias) ? columnName : tableAlias + "." + columnName;
    }
}
