package com.mdframe.forge.plugin.generator.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mdframe.forge.plugin.generator.domain.entity.AiCrudConfig;
import com.mdframe.forge.plugin.generator.dto.lowcode.LowcodeModelSchema;
import com.mdframe.forge.plugin.generator.dto.lowcode.LowcodePolicySchema;
import com.mdframe.forge.plugin.generator.service.lowcode.LowcodePolicyService;
import com.mdframe.forge.starter.core.exception.BusinessException;
import com.mdframe.forge.starter.core.session.LoginUser;
import com.mdframe.forge.starter.datascope.context.DataScopeContext;
import com.mdframe.forge.starter.datascope.enums.DataScopeType;
import com.mdframe.forge.starter.datascope.model.DataScopeComposition;
import com.mdframe.forge.starter.datascope.model.DataScopeResolution;
import com.mdframe.forge.starter.datascope.model.DataScopeResolution.Source;
import com.mdframe.forge.starter.datascope.service.IDataScopeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;

import static com.mdframe.forge.plugin.generator.service.DynamicDataScopeConditions.qualify;

/**
 * 动态低代码运行时的数据权限适配。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DynamicDataScopeService {

    private static final String DS_RELATED_IDS = "__dsRelatedIds";

    private final IDataScopeService dataScopeService;
    private final DynamicCrudRepository repository;
    private final ObjectMapper objectMapper;
    private final LowcodePolicyService policyService;
    private final FlowRelatedRecordQuery relatedRecordQuery;

    public DynamicCrudRepository.SqlCondition buildCondition(AiCrudConfig config, String tableName, String tableAlias) {
        return buildCondition(config, tableName, tableAlias, null, true);
    }

    public DynamicCrudRepository.SqlCondition buildCondition(AiCrudConfig config,
                                                             String tableName,
                                                             String tableAlias,
                                                             DataScopeContext explicitContext) {
        return buildCondition(config, tableName, tableAlias, explicitContext, true);
    }

    public DynamicCrudRepository.SqlCondition buildWriteCondition(AiCrudConfig config,
                                                                  String tableName,
                                                                  String tableAlias) {
        return buildCondition(config, tableName, tableAlias, null, false);
    }

    public DynamicCrudRepository.SqlCondition buildCondition(AiCrudConfig config,
                                                             String tableName,
                                                             String tableAlias,
                                                             DataScopeContext explicitContext,
                                                             boolean includeRelatedRecords) {
        LowcodePolicySchema policies = followSystemPolicies(config);
        if (policies == null) {
            logSkip(config, tableName, "未启用 FOLLOW_SYSTEM 数据范围策略");
            return null;
        }

        DataScopeContext context = explicitContext != null ? explicitContext : resolveContext(config);
        DataScopeType scopeType = resolveScopeType(context);
        if (scopeType == DataScopeType.ALL) {
            logSkip(config, tableName, "当前用户为全部数据权限");
            return null;
        }
        DynamicDataScopeConditions conditions = new DynamicDataScopeConditions(
                dataScopeService, repository, tableName, tableAlias, policies, context);
        UnaryOperator<DynamicCrudRepository.SqlCondition> withRelatedRecords = includeRelatedRecords
                ? base -> appendRelatedRecords(config, tableAlias, policies, context, base)
                : UnaryOperator.identity();
        DynamicCrudRepository.SqlCondition condition = effectiveCondition(scopeType, context.getComposition(),
                conditions, withRelatedRecords);
        logApplied(config, tableName, tableAlias, scopeType, policies, context, condition);
        return condition;
    }

    private DynamicCrudRepository.SqlCondition effectiveCondition(
            DataScopeType scopeType, DataScopeComposition composition, DynamicDataScopeConditions conditions,
            UnaryOperator<DynamicCrudRepository.SqlCondition> withRelatedRecords) {
        if (composition != null) {
            return composition.combine(conditions::build, DynamicDataScopeConditions::or,
                    DynamicDataScopeConditions::and, withRelatedRecords);
        }
        DynamicCrudRepository.SqlCondition condition = conditions.build(scopeType);
        return scopeType == DataScopeType.TENANT_ALL ? condition : withRelatedRecords.apply(condition);
    }

    public ReadScope previewReadScope(AiCrudConfig config, LoginUser subject) {
        LowcodePolicySchema policies = followSystemPolicies(config);
        if (policies == null) {
            return new ReadScope(null, false);
        }
        DataScopeResolution resolution = dataScopeService.explainUserDataScope(subject, roleScopeModule(config));
        DataScopeContext context = resolution.context();
        DataScopeType type = resolveScopeType(context);
        DataScopeComposition composition = context.getComposition();
        if (composition != null) {
            String issue = composition.regionConfigurationIssue(context.getRegionCode(), policies.getRegionColumn());
            if (issue != null) {
                return new ReadScope(type, false, resolution.sources(), issue);
            }
        }
        boolean allowsRelated = composition == null ? type != DataScopeType.ALL && type != DataScopeType.TENANT_ALL
                : composition.allowsRelatedRecords();
        boolean includeRelated = allowsRelated
                && relatedRecordQuery != null && policyService.isFlowRelatedVisible(policies)
                && StringUtils.isNotBlank(config.getObjectCode());
        return new ReadScope(type, includeRelated, resolution.sources(), describeComposition(composition, includeRelated));
    }

    private String describeComposition(DataScopeComposition composition, boolean includeRelated) {
        if (composition == null) {
            return null;
        }
        String description = composition.describe();
        if (includeRelated) {
            description += composition.regionRestricted() ? "，包含该区划内有权查看的流程经手记录"
                    : "，同时包含有权查看的流程经手记录";
        }
        return description;
    }

    public record ReadScope(DataScopeType type, boolean includesRelatedRecords, List<Source> sources, String description) {
        public ReadScope(DataScopeType type, boolean includesRelatedRecords) {
            this(type, includesRelatedRecords, List.of());
        }

        public ReadScope(DataScopeType type, boolean includesRelatedRecords, List<Source> sources) {
            this(type, includesRelatedRecords, sources, null);
        }
    }

    private LowcodePolicySchema followSystemPolicies(AiCrudConfig config) {
        LowcodeModelSchema model = readModelSchema(config);
        LowcodePolicySchema policies = model == null ? null : policyService.normalizeModelSchema(model);
        return policyService.isFollowSystem(policies) ? policies : null;
    }

    private DataScopeType resolveScopeType(DataScopeContext context) {
        if (context == null || context.getUserId() == null) {
            throw new BusinessException("未获取到当前用户数据权限上下文");
        }
        DataScopeType type = context.resolveScopeType();
        if (type == null) {
            throw new BusinessException("未知的数据权限范围: " + context.getMinDataScope());
        }
        return type == DataScopeType.REGION && context.isLegacyUnrestrictedProvince()
                ? DataScopeType.ALL : type;
    }

    public void enrichRows(AiCrudConfig config, List<Map<String, Object>> rows) {
        if (rows == null || rows.isEmpty() || relatedRecordQuery == null) {
            return;
        }
        LowcodeModelSchema modelSchema = readModelSchema(config);
        if (modelSchema == null) {
            return;
        }
        LowcodePolicySchema policies = policyService.normalizeModelSchema(modelSchema);
        if (!policyService.isFollowSystem(policies) || !policyService.isFlowRelatedVisible(policies)) {
            return;
        }
        String objectCode = config == null ? null : StringUtils.trimToNull(config.getObjectCode());
        if (objectCode == null) {
            return;
        }
        DataScopeContext context;
        try {
            context = resolveContext(config);
        } catch (Exception ignored) {
            return;
        }
        DataScopeComposition composition = context.getComposition();
        Set<String> regionCodes = composition != null && composition.regionRestricted()
                ? DynamicDataScopeConditions.regionCodes(dataScopeService, context.getRegionCode()) : Set.of();
        List<String> businessIds = rows.stream()
                .map(row -> row == null ? null : row.get("id"))
                .filter(java.util.Objects::nonNull)
                .map(String::valueOf)
                .distinct()
                .toList();
        if (businessIds.isEmpty()) {
            return;
        }
        Map<String, List<String>> relations = relatedRecordQuery.listRelationTypes(
                context.getTenantId(), context.getUserId(), objectCode, businessIds);
        for (Map<String, Object> row : rows) {
            enrichRow(row, policies, context, relations, regionCodes);
        }
    }

    private void enrichRow(Map<String, Object> row, LowcodePolicySchema policies, DataScopeContext context,
                           Map<String, List<String>> relations, Set<String> regionCodes) {
        if (row == null || row.get("id") == null) {
            return;
        }
        String userField = StringUtils.defaultIfBlank(policies.getUserField(), "createBy");
        Object owner = firstPresent(row, userField, policies.getUserColumn());
        boolean own = owner != null && String.valueOf(context.getUserId()).equals(String.valueOf(owner));
        DataScopeComposition composition = context.getComposition();
        boolean inBaseScope = composition == null
                ? matchesBaseScope(context.resolveScopeType(), policies, context, row, own)
                : matchesCombinedScope(composition, policies, context, row, own, regionCodes);
        row.put("_flowRelations", relations.getOrDefault(String.valueOf(row.get("id")), List.of()));
        row.put("_dataScopeAccess", inBaseScope ? "OWN" : "RELATED");
    }

    private boolean matchesCombinedScope(DataScopeComposition composition, LowcodePolicySchema policies,
                                         DataScopeContext context, Map<String, Object> row, boolean own,
                                         Set<String> regionCodes) {
        Object region = firstPresent(row, policies.getRegionField(), policies.getRegionColumn());
        return composition.combine(type -> type == DataScopeType.REGION
                        ? region != null && regionCodes.contains(String.valueOf(region))
                        : matchesBaseScope(type, policies, context, row, type == DataScopeType.SELF && own),
                Boolean::logicalOr, Boolean::logicalAnd, UnaryOperator.identity());
    }

    private boolean matchesBaseScope(DataScopeType scopeType,
                                     LowcodePolicySchema policies,
                                     DataScopeContext context,
                                     Map<String, Object> row,
                                     boolean own) {
        if (scopeType == null) {
            return true;
        }
        return switch (scopeType) {
            case ALL, TENANT_ALL -> true;
            case SELF, REGION -> own;
            case ORG, ORG_AND_CHILD, CUSTOM -> matchesOrgScope(scopeType, policies, context, row, own);
            case COMBINED -> throw new IllegalStateException("组合范围须逐项判断");
        };
    }

    private boolean matchesOrgScope(DataScopeType scopeType, LowcodePolicySchema policies, DataScopeContext context,
                                    Map<String, Object> row, boolean own) {
        Object orgValue = firstPresent(row, policies.getOrgField(), policies.getOrgColumn());
        Long orgId = orgValue == null ? null : parseLong(orgValue);
        if (scopeType == DataScopeType.CUSTOM) {
            return orgId != null && context.getCustomOrgIds() != null && context.getCustomOrgIds().contains(orgId);
        }
        if (orgId == null) {
            return own;
        }
        if (context.getOrgIds() != null && context.getOrgIds().contains(orgId)) {
            return true;
        }
        if (scopeType == DataScopeType.ORG_AND_CHILD) {
            Set<Long> childIds = dataScopeService.getOrgAndChildIds(context.getOrgIds());
            return childIds != null && childIds.contains(orgId);
        }
        return false;
    }

    private Object firstPresent(Map<String, Object> row, String field, String column) {
        if (row == null) {
            return null;
        }
        if (StringUtils.isNotBlank(field) && row.get(field) != null) {
            return row.get(field);
        }
        if (StringUtils.isNotBlank(column) && row.get(column) != null) {
            return row.get(column);
        }
        return null;
    }

    private Long parseLong(Object value) {
        try {
            return Long.valueOf(String.valueOf(value));
        } catch (Exception ignored) {
            return null;
        }
    }

    private DynamicCrudRepository.SqlCondition appendRelatedRecords(AiCrudConfig config,
                                                                    String tableAlias,
                                                                    LowcodePolicySchema policies,
                                                                    DataScopeContext context,
                                                                    DynamicCrudRepository.SqlCondition base) {
        if (relatedRecordQuery == null || !policyService.isFlowRelatedVisible(policies)) {
            return base;
        }
        String objectCode = config == null ? null : StringUtils.trimToNull(config.getObjectCode());
        if (objectCode == null) {
            return base;
        }
        List<String> relatedIds;
        try {
            relatedIds = relatedRecordQuery.listBusinessIds(context.getTenantId(), context.getUserId(), objectCode);
        } catch (Exception e) {
            log.warn("[DynamicDataScope] 读取流程经手索引失败 configKey={}, objectCode={}",
                    config.getConfigKey(), objectCode, e);
            return base;
        }
        if (relatedIds == null || relatedIds.isEmpty()) {
            return base;
        }
        String pkColumn = StringUtils.defaultIfBlank(policies.getPrimaryKeyField(), "id");
        if ("id".equalsIgnoreCase(pkColumn)) {
            pkColumn = "id";
        }
        try {
            repository.validateIdentifier(pkColumn);
        } catch (Exception e) {
            return base;
        }
        Map<String, Object> params = new LinkedHashMap<>();
        if (base != null && base.params() != null) {
            params.putAll(base.params());
        }
        params.put(DS_RELATED_IDS, relatedIds);
        String relatedSql = qualify(tableAlias, pkColumn) + " IN (:" + DS_RELATED_IDS + ")";
        if (base == null || StringUtils.isBlank(base.sql()) || "1 = 0".equals(base.sql())) {
            return new DynamicCrudRepository.SqlCondition(relatedSql, params);
        }
        return new DynamicCrudRepository.SqlCondition("(" + base.sql() + " OR " + relatedSql + ")", params);
    }

    private DataScopeContext resolveContext(AiCrudConfig config) {
        DataScopeContext context;
        try {
            String module = roleScopeModule(config);
            context = module == null ? dataScopeService.getCurrentUserDataScope()
                    : dataScopeService.getCurrentUserDataScope(module);
        } catch (Exception e) {
            log.warn("[DynamicDataScopeService] 获取当前用户数据权限失败, configKey={}",
                    config == null ? null : config.getConfigKey(), e);
            throw new BusinessException("未获取到当前用户数据权限上下文");
        }
        if (context == null || context.getUserId() == null) {
            throw new BusinessException("未获取到当前用户数据权限上下文");
        }
        return context;
    }

    static String roleScopeModule(AiCrudConfig config) {
        String objectCode = config == null ? null : StringUtils.trimToNull(config.getObjectCode());
        return objectCode == null ? null : "ai:business:" + objectCode;
    }

    private LowcodeModelSchema readModelSchema(AiCrudConfig config) {
        if (config == null || !"LOWCODE".equals(config.getBuildMode()) || StringUtils.isBlank(config.getModelSchema())) {
            return null;
        }
        try {
            return objectMapper.readValue(config.getModelSchema(), LowcodeModelSchema.class);
        } catch (Exception e) {
            throw new BusinessException("低代码模型协议格式不正确");
        }
    }

    private void logSkip(AiCrudConfig config, String tableName, String reason) {
        log.debug("[DynamicDataScope] skip configKey={}, table={}, buildMode={}, publishStatus={}, reason={}",
                config == null ? null : config.getConfigKey(),
                tableName,
                config == null ? null : config.getBuildMode(),
                config == null ? null : config.getPublishStatus(),
                reason);
    }

    private void logApplied(AiCrudConfig config,
                            String tableName,
                            String tableAlias,
                            DataScopeType scopeType,
                            LowcodePolicySchema policies,
                            DataScopeContext context,
                            DynamicCrudRepository.SqlCondition condition) {
        if (condition == null) {
            logSkip(config, tableName, "数据范围未生成 SQL 条件: scopeType=" + scopeType);
            return;
        }
        log.debug("[DynamicDataScope] apply configKey={}, table={}, alias={}, scopeType={}, roleDataScope={}, "
                        + "tenantColumn={}, userColumn={}, orgColumn={}, regionColumn={}, sql={}, paramKeys={}",
                config == null ? null : config.getConfigKey(),
                tableName,
                tableAlias,
                scopeType,
                context.getMinDataScope(),
                policies.getTenantColumn(),
                policies.getUserColumn(),
                policies.getOrgColumn(),
                policies.getRegionColumn(),
                condition.sql(),
                condition.params() == null ? Set.of() : condition.params().keySet());
    }
}
