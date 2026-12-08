package com.mdframe.forge.plugin.data.service.impl;

import com.mdframe.forge.plugin.data.entity.DataDatasetRowScope;
import com.mdframe.forge.plugin.data.enums.DataDatasetRowScopeStrategyEnum;
import com.mdframe.forge.plugin.data.service.impl.DatasetRowScopeSql.Predicate;
import com.mdframe.forge.plugin.data.support.DataDatasetRowScopeCondition;
import com.mdframe.forge.starter.core.exception.BusinessException;
import com.mdframe.forge.starter.datascope.context.DataScopeContext;
import com.mdframe.forge.starter.datascope.enums.DataScopeType;
import com.mdframe.forge.starter.datascope.model.DataScopeComposition;
import com.mdframe.forge.starter.datascope.service.IDataScopeService;

import java.util.List;
import java.util.function.Function;
import java.util.function.UnaryOperator;

record DatasetSystemRowScope(DataDatasetRowScope mapping, DatasetRowScopeSql sql, DataScopeContext context,
                             IDataScopeService dataScopes, Function<String, List<String>> directRegionCodes) {
    DataDatasetRowScopeCondition build() {
        DataScopeType type = context.resolveScopeType();
        if (type == null) {
            throw new BusinessException("数据集无法解析当前成员的角色数据范围");
        }
        Predicate tenant = sql.equal(mapping.getTenantColumn(), "租户字段", "__scopeTenantId", context.getTenantId());
        DataScopeComposition composition = context.getComposition();
        Predicate access = composition == null ? buildScope(type)
                : composition.combine(this::buildScope, Predicate::or, Predicate::and, UnaryOperator.identity());
        return Predicate.condition(Predicate.and(tenant, access));
    }

    private Predicate buildScope(DataScopeType type) {
        return switch (type) {
            case ALL, TENANT_ALL -> null;
            case SELF -> sql.equal(mapping.getUserColumn(), "用户字段", "__scopeUserId", context.getUserId());
            case ORG -> orgScope(type, context.getOrgIds());
            case ORG_AND_CHILD -> orgScope(type, dataScopes.getOrgAndChildIds(context.getOrgIds()));
            case CUSTOM -> orgScope(type, context.getCustomOrgIds());
            case REGION -> regionScope();
            case COMBINED -> throw new IllegalStateException("数据集组合范围须按维度生成");
        };
    }

    private Predicate orgScope(DataScopeType type, Iterable<Long> ids) {
        return sql.in(mapping.getOrgColumn(), "组织字段", "__scope" + type.name() + "_", ids);
    }

    private Predicate regionScope() {
        DatasetRowScopeSql.requireColumn(mapping.getRegionColumn(), "行政区划字段");
        String code = context.getRegionCode();
        if (code == null || code.isBlank()) {
            return Predicate.denyAll();
        }
        Iterable<String> codes = switch (DataDatasetRowScopeStrategyEnum.getByCode(mapping.getRegionStrategy())) {
            case SELF -> List.of(code);
            case SELF_AND_CHILDREN -> directRegionCodes.apply(code);
            case SELF_AND_DESCENDANTS -> dataScopes.getRegionAndChildCodes(code);
        };
        return sql.in(mapping.getRegionColumn(), "行政区划字段", "__scopeRegion", codes);
    }
}
