package com.mdframe.forge.starter.datascope.service.impl;

import com.mdframe.forge.starter.core.session.LoginUser;
import com.mdframe.forge.starter.datascope.config.DataScopeProperties;
import com.mdframe.forge.starter.datascope.config.DataScopeProperties.RoleMergeMode;
import com.mdframe.forge.starter.datascope.context.DataScopeContext;
import com.mdframe.forge.starter.datascope.entity.SysDataScopeConfig;
import com.mdframe.forge.starter.datascope.entity.SysRoleDataScope;
import com.mdframe.forge.starter.datascope.entity.SysRoleModuleDataScope;
import com.mdframe.forge.starter.datascope.enums.DataScopeType;
import com.mdframe.forge.starter.datascope.event.DataScopeCacheRefreshedEvent;
import com.mdframe.forge.starter.datascope.mapper.*;
import com.mdframe.forge.starter.datascope.model.DataScopeRegionInfo;
import com.mdframe.forge.starter.datascope.model.DataScopeResolution;
import com.mdframe.forge.starter.datascope.model.DataScopeResolution.Kind;
import com.mdframe.forge.starter.datascope.model.DataScopeResolution.Source;
import com.mdframe.forge.starter.datascope.model.DataScopeRoleInfo;
import com.mdframe.forge.starter.tenant.context.TenantContextHolder;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DataScopeServiceImplTest {
    private final SysDataScopeConfigMapper mapper = mock(SysDataScopeConfigMapper.class);
    private final DataScopeRoleMapper roleMapper = mock(DataScopeRoleMapper.class);
    private final SysRoleDataScopeMapper customScopeMapper = mock(SysRoleDataScopeMapper.class);
    private final SysRoleModuleDataScopeMapper moduleScopeMapper = mock(SysRoleModuleDataScopeMapper.class);
    private final DataScopeRegionMapper regionMapper = mock(DataScopeRegionMapper.class);
    private final ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
    private final DataScopeProperties properties = new DataScopeProperties();
    private final DataScopeServiceImpl service = new DataScopeServiceImpl(mapper,
            roleMapper, mock(DataScopeOrgMapper.class), customScopeMapper, moduleScopeMapper, regionMapper,
            properties, publisher);

    @Test
    void standardCodesMatchTheRoleDictionary() {
        assertEquals(DataScopeType.TENANT_ALL, DataScopeType.getByCode(2));
        assertEquals(2, DataScopeType.TENANT_ALL.getCode());
        assertEquals(DataScopeType.SELF, DataScopeType.getByCode(5));
        assertEquals(5, DataScopeType.SELF.getCode());
        assertEquals(DataScopeType.CUSTOM, DataScopeType.getByCode(8));
        assertNull(DataScopeType.getByRoleDataScope(99));
    }

    @Test
    void shouldUsePersonalScopeForMissingRoleScopesWithoutInheritingCustomOrganizations() {
        when(customScopeMapper.selectAllRoleDataScopes()).thenReturn(List.of(customScope(10L, 99L)));

        DataScopeContext noRoles = service.resolveUserDataScope(normalUser(List.of()), null);
        assertEquals(DataScopeType.SELF, noRoles.resolveScopeType());
        DataScopeContext context = service.resolveUserDataScope(normalUser(List.of(10L)), null);
        assertEquals(DataScopeType.SELF, context.resolveScopeType());
        assertNull(context.getCustomOrgIds());
        assertEquals(List.of(new Source(Kind.PERSONAL_FALLBACK)),
                service.explainUserDataScope(normalUser(List.of(10L)), null).sources());
    }

    @Test
    void shouldIgnoreAdminOnlyRoleDefaultForOrdinaryUserAndKeepExplicitPageOverride() {
        DataScopeRoleInfo role = role(10L, DataScopeType.TENANT_ALL.getCode());
        SysRoleModuleDataScope pageScope = new SysRoleModuleDataScope();
        pageScope.setRoleId(10L);
        pageScope.setModuleCode("business:directory");
        pageScope.setDataScope(DataScopeType.ALL.getCode());
        when(roleMapper.selectActiveRoleDataScopes()).thenReturn(List.of(role));
        when(moduleScopeMapper.selectAllRoleModuleDataScopes()).thenReturn(List.of(pageScope));

        LoginUser user = normalUser(List.of(10L));
        assertEquals(DataScopeType.SELF, service.resolveUserDataScope(user, "business:records").resolveScopeType());
        assertEquals(DataScopeType.ALL, service.resolveUserDataScope(user, "business:directory").resolveScopeType());
    }

    @Test
    void shouldUseCanonicalScopeCodesForAdministrators() {
        LoginUser user = normalUser(List.of());
        user.setUserType(1);
        DataScopeContext tenantAdmin = service.resolveUserDataScope(user, "business:records");
        assertEquals(2, tenantAdmin.getMinDataScope());
        assertEquals(DataScopeType.TENANT_ALL, tenantAdmin.resolveScopeType());

        user.setUserType(0);
        assertEquals(DataScopeType.ALL, service.resolveUserDataScope(user, "business:records").resolveScopeType());
    }

    @Test
    void shouldInterpretLegacyTenantScopeAfterChoosingTheWinningRole() {
        String moduleCode = "business:employees";
        SysRoleModuleDataScope legacyPageScope = new SysRoleModuleDataScope();
        legacyPageScope.setRoleId(10L);
        legacyPageScope.setModuleCode(moduleCode);
        legacyPageScope.setDataScope(6);
        when(moduleScopeMapper.selectAllRoleModuleDataScopes()).thenReturn(List.of(legacyPageScope));
        when(roleMapper.selectActiveRoleDataScopes()).thenReturn(List.of(
                role(10L, 6), role(11L, DataScopeType.ORG.getCode())));

        LoginUser legacyMember = normalUser(List.of(10L));
        assertEquals(DataScopeType.SELF, service.resolveUserDataScope(legacyMember, null).resolveScopeType());
        DataScopeContext pageScope = service.resolveUserDataScope(legacyMember, moduleCode);
        assertEquals(6, pageScope.getMinDataScope());
        assertEquals(DataScopeType.TENANT_ALL, pageScope.resolveScopeType());

        DataScopeResolution combined = service.explainUserDataScope(normalUser(List.of(10L, 11L)), moduleCode);
        assertEquals(DataScopeType.ORG, combined.context().resolveScopeType());
        assertEquals(List.of(new Source(Kind.ROLE_DEFAULT, 11L, null)), combined.sources());
    }

    @Test
    void combinesOrganizationAndPersonalScopesWithThePageRegionOverride() {
        properties.setRoleMergeMode(RoleMergeMode.BY_DIMENSION);
        String module = "business:employees";
        SysRoleModuleDataScope override = new SysRoleModuleDataScope();
        override.setRoleId(13L);
        override.setModuleCode(module);
        override.setDataScope(DataScopeType.REGION.getCode());
        when(moduleScopeMapper.selectAllRoleModuleDataScopes()).thenReturn(List.of(override));
        when(roleMapper.selectActiveRoleDataScopes()).thenReturn(List.of(
                role(10L, DataScopeType.ORG.getCode()),
                role(11L, DataScopeType.ORG_AND_CHILD.getCode()),
                role(12L, DataScopeType.SELF.getCode()),
                role(13L, DataScopeType.SELF.getCode())));

        DataScopeResolution result = service.explainUserDataScope(normalUser(List.of(10L, 11L, 12L, 13L)), module);
        assertEquals(DataScopeType.COMBINED, result.context().resolveScopeType());
        assertEquals(List.of(DataScopeType.SELF, DataScopeType.ORG_AND_CHILD), result.context().getComposition().accessScopes());
        assertTrue(result.context().getComposition().regionRestricted());
        assertEquals(List.of(new Source(Kind.ROLE_DEFAULT, 11L, null),
                new Source(Kind.ROLE_DEFAULT, 12L, null),
                new Source(Kind.PAGE_OVERRIDE, 13L, DataScopeType.SELF)), result.sources());
    }

    @Test
    void keepsRegionWhenAPageGrantCoversTheWholeTenant() {
        properties.setRoleMergeMode(RoleMergeMode.BY_DIMENSION);
        String module = "business:employees";
        SysRoleModuleDataScope override = new SysRoleModuleDataScope();
        override.setRoleId(11L);
        override.setModuleCode(module);
        override.setDataScope(DataScopeType.TENANT_ALL.getCode());
        when(moduleScopeMapper.selectAllRoleModuleDataScopes()).thenReturn(List.of(override));
        when(roleMapper.selectActiveRoleDataScopes()).thenReturn(List.of(
                role(10L, DataScopeType.REGION.getCode()), role(11L, DataScopeType.ORG.getCode())));

        DataScopeContext context = service.resolveUserDataScope(normalUser(List.of(10L, 11L)), module);

        assertEquals(DataScopeType.COMBINED, context.resolveScopeType());
        assertEquals(List.of(DataScopeType.TENANT_ALL), context.getComposition().accessScopes());
        assertTrue(context.getComposition().regionRestricted());
        assertFalse(context.getComposition().allowsRelatedRecords());
    }

    @Test
    void composesOverridesOnlyForActiveRolesEvenWhenTheirDefaultsAreUnset() {
        properties.setRoleMergeMode(RoleMergeMode.BY_DIMENSION);
        String module = "business:employees";
        SysRoleModuleDataScope active = new SysRoleModuleDataScope();
        active.setRoleId(10L);
        active.setModuleCode(module);
        active.setDataScope(DataScopeType.ORG.getCode());
        SysRoleModuleDataScope inactive = new SysRoleModuleDataScope();
        inactive.setRoleId(11L);
        inactive.setModuleCode(module);
        inactive.setDataScope(DataScopeType.TENANT_ALL.getCode());
        when(moduleScopeMapper.selectAllRoleModuleDataScopes()).thenReturn(List.of(active, inactive));
        when(roleMapper.selectActiveRoleDataScopes()).thenReturn(List.of(role(10L, null)));

        DataScopeResolution result = service.explainUserDataScope(normalUser(List.of(10L, 11L)), module);

        assertEquals(DataScopeType.ORG, result.context().resolveScopeType());
        assertEquals(List.of(new Source(Kind.PAGE_OVERRIDE, 10L, null)), result.sources());
    }

    @Test
    void shouldExplainOnlyRolesThatDetermineTheEffectivePageScope() {
        String moduleCode = "business:employees";
        SysRoleModuleDataScope pageScope = new SysRoleModuleDataScope();
        pageScope.setRoleId(10L);
        pageScope.setModuleCode(moduleCode);
        pageScope.setDataScope(DataScopeType.ORG.getCode());
        when(moduleScopeMapper.selectAllRoleModuleDataScopes()).thenReturn(List.of(pageScope));
        when(roleMapper.selectActiveRoleDataScopes()).thenReturn(List.of(
                role(10L, DataScopeType.SELF.getCode()), role(11L, DataScopeType.ORG.getCode()),
                role(12L, DataScopeType.ORG_AND_CHILD.getCode())));

        LoginUser user = normalUser(List.of(10L, 11L, 12L));
        DataScopeResolution resolution = service.explainUserDataScope(user, moduleCode);
        assertEquals(service.resolveUserDataScope(user, moduleCode).resolveScopeType(), resolution.context().resolveScopeType());
        assertEquals(List.of(new Source(Kind.PAGE_OVERRIDE, 10L, DataScopeType.SELF),
                new Source(Kind.ROLE_DEFAULT, 11L, null)), resolution.sources());
    }

    @Test
    void shouldCollectCustomOrganizationsOnlyFromRolesThatSupplyTheEffectiveScope() {
        when(roleMapper.selectActiveRoleDataScopes()).thenReturn(List.of(
                role(10L, DataScopeType.CUSTOM.getCode()), role(11L, DataScopeType.REGION.getCode()),
                role(12L, DataScopeType.SELF.getCode())));
        when(customScopeMapper.selectAllRoleDataScopes()).thenReturn(List.of(
                customScope(10L, 30L), customScope(11L, 31L), customScope(12L, 32L)));

        DataScopeResolution resolution = service.explainUserDataScope(normalUser(List.of(10L, 11L, 12L)), null);
        assertEquals(DataScopeType.CUSTOM, resolution.context().resolveScopeType());
        assertEquals(Set.of(30L), resolution.context().getCustomOrgIds());
        assertEquals(List.of(new Source(Kind.ROLE_DEFAULT, 10L, null)), resolution.sources());

        DataScopeContext personal = service.resolveUserDataScope(normalUser(List.of(12L)), null);
        assertEquals(DataScopeType.SELF, personal.resolveScopeType());
        assertTrue(personal.getCustomOrgIds().isEmpty());
    }

    @Test
    void shouldKeepDisabledRulesInTheRuntimeSnapshot() {
        SysDataScopeConfig config = new SysDataScopeConfig();
        config.setTenantId(1L);
        config.setMapperMethod("example.OrderMapper.page");
        config.setEnabled(0);
        when(mapper.selectRuntimeConfigs()).thenReturn(List.of(config));
        service.reloadLocalDataScopeCache();
        assertSame(config, service.getDataScopeConfig("example.OrderMapper.page"));
        verifyNoInteractions(publisher);
    }

    @Test
    void shouldPreferTenantDisabledRuleOverDefaultEnabledRule() {
        SysDataScopeConfig fallback = new SysDataScopeConfig();
        fallback.setTenantId(1L);
        fallback.setMapperMethod("example.OrderMapper.page");
        fallback.setEnabled(1);
        SysDataScopeConfig disabled = new SysDataScopeConfig();
        disabled.setTenantId(2L);
        disabled.setMapperMethod(fallback.getMapperMethod());
        disabled.setEnabled(0);
        when(mapper.selectRuntimeConfigs()).thenReturn(List.of(fallback, disabled));
        service.reloadLocalDataScopeCache();
        TenantContextHolder.executeWithTenant(2L, () -> {
            assertSame(disabled, service.getDataScopeConfig(fallback.getMapperMethod()));
        });
    }

    @Test
    void shouldBroadcastOnlyExplicitRefreshAndNeverPublishFailedLoads() {
        service.refreshDataScopeCache();
        verify(publisher).publishEvent(any(DataScopeCacheRefreshedEvent.class));
        clearInvocations(publisher);
        service.reloadLocalDataScopeCache();
        verifyNoInteractions(publisher);
        when(mapper.selectRuntimeConfigs()).thenThrow(new IllegalStateException("database unavailable"));
        assertThrows(IllegalStateException.class, service::refreshDataScopeCache);
        verifyNoInteractions(publisher);
        doReturn(List.of()).when(mapper).selectRuntimeConfigs();
        assertNull(service.getDataScopeConfig("example.OrderMapper.page"));
    }

    @Test
    void shouldExpandRegionDescendantsAcrossCountyStreetVillage() {
        DataScopeRegionInfo county = region("110101", "110100");
        DataScopeRegionInfo street = region("110101001", "110101");
        DataScopeRegionInfo village = region("110101001001", "110101001");
        when(regionMapper.selectAllRegions()).thenReturn(List.of(county, street, village));
        when(mapper.selectRuntimeConfigs()).thenReturn(List.of());

        service.reloadLocalDataScopeCache();

        assertEquals(Set.of("110101", "110101001", "110101001001"),
                service.getRegionAndChildCodes("110101"));
        assertEquals(Set.of("110101001", "110101001001"),
                service.getRegionAndChildCodes("110101001"));
        assertEquals(Set.of("110101001001"),
                service.getRegionAndChildCodes("110101001001"));
    }

    private static DataScopeRegionInfo region(String code, String parentCode) {
        DataScopeRegionInfo info = new DataScopeRegionInfo();
        info.setCode(code);
        info.setParentCode(parentCode);
        return info;
    }

    private static LoginUser normalUser(List<Long> roleIds) {
        LoginUser user = new LoginUser();
        user.setUserId(7L);
        user.setTenantId(9L);
        user.setRoleIds(roleIds);
        return user;
    }

    private static DataScopeRoleInfo role(Long id, Integer dataScope) {
        DataScopeRoleInfo role = new DataScopeRoleInfo();
        role.setRoleId(id);
        role.setDataScope(dataScope);
        return role;
    }

    private static SysRoleDataScope customScope(Long roleId, Long orgId) {
        SysRoleDataScope scope = new SysRoleDataScope();
        scope.setRoleId(roleId);
        scope.setOrgId(orgId);
        return scope;
    }

}
