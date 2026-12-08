package com.mdframe.forge.starter.datascope.service.impl;

import com.mdframe.forge.starter.datascope.context.DataScopeContext;
import com.mdframe.forge.starter.datascope.enums.DataScopeType;
import com.mdframe.forge.starter.datascope.model.DataScopeComposition;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

final class RoleDataScopeSelection {
    private static final Comparator<RoleScope> LEGACY_ORDER = Comparator
            .comparingInt(RoleScope::priority)
            .thenComparing(scope -> scope.type() != DataScopeType.CUSTOM);

    private RoleDataScopeSelection() {
    }

    static List<Long> resolve(DataScopeContext context, Function<Long, Integer> scopeCode,
                              Function<Long, Set<Long>> customOrganizations, boolean combineByDimension) {
        List<RoleScope> scopes = context.getRoleIds().stream().filter(Objects::nonNull).distinct()
                .map(roleId -> toScope(roleId, scopeCode.apply(roleId), customOrganizations))
                .filter(Objects::nonNull)
                .toList();
        if (scopes.isEmpty()) {
            context.setMinDataScope(DataScopeType.SELF.getCode());
            return List.of();
        }

        List<RoleScope> contributingScopes = combineByDimension
                ? combine(context, scopes) : chooseByPriority(scopes);
        context.setMinDataScope(contributingScopes.get(0).code());
        context.setCustomOrgIds(contributingScopes.stream()
                .flatMap(scope -> scope.customOrganizations().stream())
                .collect(Collectors.toUnmodifiableSet()));
        return contributingScopes.stream().map(RoleScope::roleId).toList();
    }

    private static List<RoleScope> combine(DataScopeContext context, List<RoleScope> scopes) {
        Set<DataScopeType> types = scopes.stream().map(RoleScope::type)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(DataScopeType.class)));
        DataScopeComposition composition = DataScopeComposition.from(types);
        context.setComposition(composition);
        return scopes.stream().filter(scope -> composition.includes(scope.type())).toList();
    }

    private static List<RoleScope> chooseByPriority(List<RoleScope> scopes) {
        RoleScope winner = scopes.stream().min(LEGACY_ORDER).orElseThrow();
        return scopes.stream().filter(scope -> LEGACY_ORDER.compare(scope, winner) == 0).toList();
    }

    private static RoleScope toScope(Long roleId, Integer code, Function<Long, Set<Long>> customOrganizations) {
        if (code == null) {
            return null;
        }
        DataScopeType type = DataScopeType.getByRoleDataScope(code);
        if (type == null) {
            throw new IllegalStateException("未知的角色数据范围编码: " + code);
        }
        Set<Long> orgIds = type == DataScopeType.CUSTOM ? customOrganizations.apply(roleId) : Set.of();
        return new RoleScope(roleId, code, type, orgIds);
    }

    private record RoleScope(Long roleId, Integer code, DataScopeType type, Set<Long> customOrganizations) {
        int priority() {
            return type == DataScopeType.CUSTOM ? DataScopeType.ROLE_SELF_CODE : code;
        }
    }
}
