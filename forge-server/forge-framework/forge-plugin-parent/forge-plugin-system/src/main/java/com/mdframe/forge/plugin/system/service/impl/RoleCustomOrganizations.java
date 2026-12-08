package com.mdframe.forge.plugin.system.service.impl;

import com.mdframe.forge.plugin.system.constant.SystemConstants;
import com.mdframe.forge.plugin.system.entity.SysRole;
import com.mdframe.forge.plugin.system.mapper.SysOrgMapper;
import com.mdframe.forge.plugin.system.vo.RoleDataScopeSettingsVO;
import com.mdframe.forge.starter.core.enums.EnableStatus;
import com.mdframe.forge.starter.core.exception.BusinessException;
import com.mdframe.forge.starter.datascope.entity.SysRoleDataScope;
import com.mdframe.forge.starter.datascope.mapper.SysRoleDataScopeMapper;
import com.mdframe.forge.starter.tenant.context.TenantContextHolder;
import lombok.RequiredArgsConstructor;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** 角色自定义数据组织。与角色发放组织独立维护。 */
@RequiredArgsConstructor
final class RoleCustomOrganizations {
    private final SysRoleDataScopeMapper mapper;
    private final SysOrgMapper orgMapper;

    void describe(SysRole role, RoleDataScopeSettingsVO settings) {
        List<SysRoleDataScope> selections = selections(role);
        settings.setCustomOrgIds(selections.stream().map(SysRoleDataScope::getOrgId).toList());
        settings.setLegacyCustomOrgs(selections.stream()
                .anyMatch(selection -> !EnableStatus.ENABLED.matches(selection.getExplicitSelection())));
        settings.setOrganizations(TenantContextHolder.executeIgnore(
                () -> orgMapper.selectDataScopeOrganizations(role.getTenantId())));
    }

    void validate(SysRole role, List<Long> orgIds, Integer defaultScope, Collection<Integer> moduleScopes) {
        if (orgIds != null) {
            validateOrganizationIds(role.getTenantId(), orgIds);
        } else if ((isCustom(defaultScope) || moduleScopes.contains(SystemConstants.RoleDataScope.CUSTOM))
                && selections(role).isEmpty()) {
            throw new BusinessException("请先在角色授权中选择可见数据的组织");
        }
    }

    private void validateOrganizationIds(Long tenantId, List<Long> orgIds) {
        if (orgIds.isEmpty()) {
            throw new BusinessException("请选择至少一个可见组织");
        }
        Set<Long> selectable = TenantContextHolder.executeIgnore(() -> orgMapper.selectDataScopeOrganizations(tenantId))
                .stream().map(RoleDataScopeSettingsVO.Organization::getId).collect(Collectors.toSet());
        if (!selectable.containsAll(orgIds)) {
            throw new BusinessException("可见组织必须属于角色所在租户且处于启用状态");
        }
    }

    void replace(SysRole role, List<Long> orgIds) {
        mapper.deleteSelections(role.getTenantId(), role.getId());
        for (Long orgId : orgIds.stream().distinct().toList()) {
            SysRoleDataScope selection = new SysRoleDataScope();
            selection.setTenantId(role.getTenantId());
            selection.setRoleId(role.getId());
            selection.setOrgId(orgId);
            selection.setExplicitSelection(EnableStatus.ENABLED.getCode());
            mapper.insert(selection);
        }
    }

    private List<SysRoleDataScope> selections(SysRole role) {
        return TenantContextHolder.executeIgnore(() -> mapper.selectSelections(role.getTenantId(), role.getId()));
    }

    static boolean isCustom(Integer code) {
        return Objects.equals(code, SystemConstants.RoleDataScope.CUSTOM);
    }
}
