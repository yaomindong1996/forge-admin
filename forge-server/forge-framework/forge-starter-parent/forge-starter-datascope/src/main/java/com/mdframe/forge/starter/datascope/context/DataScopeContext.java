package com.mdframe.forge.starter.datascope.context;

import com.mdframe.forge.starter.datascope.enums.DataScopeType;
import com.mdframe.forge.starter.datascope.model.DataScopeComposition;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Set;

/**
 * 数据权限上下文信息
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DataScopeContext {
    private static final int PROVINCE_LEVEL = 1;
    
    /**
     * 用户ID
     */
    private Long userId;
    
    /**
     * 用户所属组织ID列表
     */
    private List<Long> orgIds;

    /**
     * 当前组织ID
     */
    private Long activeOrgId;
    
    /**
     * 用户角色ID列表
     */
    private List<Long> roleIds;
    
    /**
     * 原始角色编码。兼容原有选择顺序。组合范围以 composition 为准。
     */
    private Integer minDataScope;
    
    /**
     * 自定义数据权限组织ID集合
     */
    private Set<Long> customOrgIds;
    
    /**
     * 租户ID
     */
    private Long tenantId;

    /**
     * 用户所属行政区划编码（对应 sys_region_code.code）
     */
    private String regionCode;

    /**
     * 行政级别（1-省/自治区, 2-市/盟, 3-区/县/旗, 4-街道）
     */
    private Integer regionLevel;

    /**
     * 行政区划祖级编码链（如："150000,150100,150102"）
     */
    private String regionAncestors;

    private DataScopeComposition composition;

    public DataScopeContext(Long userId, List<Long> orgIds, Long activeOrgId, List<Long> roleIds,
                            Integer minDataScope, Set<Long> customOrgIds, Long tenantId, String regionCode,
                            Integer regionLevel, String regionAncestors) {
        this(userId, orgIds, activeOrgId, roleIds, minDataScope, customOrgIds, tenantId, regionCode, regionLevel,
                regionAncestors, null);
    }

    public DataScopeType resolveScopeType() {
        return composition == null
                ? DataScopeType.getByRoleDataScope(minDataScope)
                : composition.type();
    }

    public boolean isLegacyUnrestrictedProvince() {
        return composition == null && Integer.valueOf(PROVINCE_LEVEL).equals(regionLevel);
    }
}
