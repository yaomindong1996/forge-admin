package com.mdframe.forge.starter.datascope.model;

import com.mdframe.forge.starter.datascope.enums.DataScopeType;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.BinaryOperator;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

/** 角色授予的主体范围取并集，行政区划约束叠加在并集外层。 */
public record DataScopeComposition(List<DataScopeType> accessScopes, boolean regionRestricted) {
    public DataScopeComposition {
        accessScopes = List.copyOf(accessScopes);
        if (!regionRestricted && accessScopes.isEmpty()) {
            throw new IllegalArgumentException("数据范围组合至少需要一个有效范围");
        }
    }

    public static DataScopeComposition from(Set<DataScopeType> types) {
        boolean regionRestricted = types.contains(DataScopeType.REGION);
        if (types.contains(DataScopeType.ALL)) {
            return new DataScopeComposition(List.of(DataScopeType.ALL), regionRestricted);
        }
        if (types.contains(DataScopeType.TENANT_ALL)) {
            return new DataScopeComposition(List.of(DataScopeType.TENANT_ALL), regionRestricted);
        }
        boolean includesChildOrganizations = types.contains(DataScopeType.ORG_AND_CHILD);
        List<DataScopeType> accessScopes = types.stream()
                .filter(type -> type != DataScopeType.REGION)
                .filter(type -> type != DataScopeType.ORG || !includesChildOrganizations)
                .sorted()
                .toList();
        return new DataScopeComposition(accessScopes, regionRestricted);
    }

    public boolean includes(DataScopeType type) {
        return type == DataScopeType.REGION ? regionRestricted : accessScopes.contains(type);
    }

    public DataScopeType type() {
        if (regionRestricted) {
            return accessScopes.isEmpty() ? DataScopeType.REGION : DataScopeType.COMBINED;
        }
        return accessScopes.size() == 1 ? accessScopes.get(0) : DataScopeType.COMBINED;
    }

    public boolean allowsRelatedRecords() {
        return !accessScopes.isEmpty() && !accessScopes.contains(DataScopeType.ALL)
                && !accessScopes.contains(DataScopeType.TENANT_ALL);
    }

    /** null 表示此维度没有谓词。区划谓词必须存在，缺少映射时由调用方拒绝查询或返回恒假条件。 */
    public <T> T combine(Function<DataScopeType, T> condition, BinaryOperator<T> union,
                         BinaryOperator<T> intersection, UnaryOperator<T> includeRelatedRecords) {
        T access = accessScopes.stream().map(condition).filter(Objects::nonNull).reduce(union).orElse(null);
        if (allowsRelatedRecords()) {
            access = includeRelatedRecords.apply(access);
        }
        if (!regionRestricted) {
            return access;
        }
        T region = Objects.requireNonNull(condition.apply(DataScopeType.REGION), "缺少行政区划条件");
        return access == null ? region : intersection.apply(access, region);
    }

    public String describe() {
        if (accessScopes.isEmpty()) {
            return "查看成员行政区划内的记录";
        }
        String access = accessScopes.stream().map(DataScopeComposition::scopeLabel).collect(Collectors.joining("或"));
        return regionRestricted ? "查看" + access + "，且限定在成员行政区划内" : "查看" + access;
    }

    public String regionConfigurationIssue(String regionCode, String regionColumn) {
        if (regionRestricted) {
            if (regionCode == null || regionCode.isBlank()) {
                return "成员或当前组织缺少有效行政区划，当前页面没有匹配记录";
            }
            if (regionColumn == null || regionColumn.isBlank()) {
                return "当前页面未映射行政区划字段，无法按数据权限查询";
            }
        }
        return null;
    }

    private static String scopeLabel(DataScopeType type) {
        return switch (type) {
            case ALL, TENANT_ALL -> "当前租户内的记录";
            case SELF -> "本人记录";
            case ORG -> "当前组织的记录";
            case ORG_AND_CHILD -> "当前组织及下级组织的记录";
            case CUSTOM -> "角色指定组织的记录";
            case REGION, COMBINED -> throw new IllegalArgumentException("不是可合并的主体范围: " + type);
        };
    }
}
