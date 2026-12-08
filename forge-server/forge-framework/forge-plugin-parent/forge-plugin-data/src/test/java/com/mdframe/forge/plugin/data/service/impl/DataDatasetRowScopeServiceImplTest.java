package com.mdframe.forge.plugin.data.service.impl;

import com.mdframe.forge.plugin.data.entity.DataDataset;
import com.mdframe.forge.plugin.data.entity.DataDatasetRowScope;
import com.mdframe.forge.plugin.data.enums.DataDatasetRowScopeTypeEnum;
import com.mdframe.forge.plugin.data.mapper.DataDatasetRowScopeMapper;
import com.mdframe.forge.plugin.data.support.SqlServerDialect;
import com.mdframe.forge.starter.core.context.ExecutionIdentity;
import com.mdframe.forge.starter.core.context.ExecutionIdentityContextHolder;
import com.mdframe.forge.starter.core.exception.BusinessException;
import com.mdframe.forge.starter.core.session.LoginUser;
import com.mdframe.forge.starter.datascope.config.DataScopeProperties;
import com.mdframe.forge.starter.datascope.config.DataScopeProperties.RoleMergeMode;
import com.mdframe.forge.starter.datascope.service.IDataScopeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class DataDatasetRowScopeServiceImplTest {
    private final DataDatasetRowScopeMapper mapper = mock(DataDatasetRowScopeMapper.class);
    private final DataScopeProperties properties = new DataScopeProperties();
    @SuppressWarnings("unchecked")
    private final ObjectProvider<IDataScopeService> systemScopes = mock(ObjectProvider.class);
    private final DataDatasetRowScopeServiceImpl scopes = new DataDatasetRowScopeServiceImpl(mapper, properties, systemScopes);
    private final DataDataset dataset = new DataDataset();
    private final SqlServerDialect dialect = new SqlServerDialect();

    @BeforeEach
    void setupDataset() {
        dataset.setId(81L);
        dataset.setTenantId(1L);
    }

    @Test
    void legacyScopeUsesTheConfiguredDatasetOrganizationWithNoSystemResolver() {
        when(mapper.selectByDatasetId(1L, 81L)).thenReturn(enabledScope());
        when(mapper.selectMinDataScope(1L, List.of(31L))).thenReturn(DataDatasetRowScopeTypeEnum.ORG.getCode());

        try (var ignored = ExecutionIdentityContextHolder.open(member())) {
            var result = scopes.buildCondition(dataset, dialect);
            assertThat(result.getConditionSql()).isEqualTo("AND [department_id] IN (:__scopeOrg0)");
            assertThat(result.getParams()).isEqualTo(Map.of("__scopeOrg0", 73L));
        }
        verifyNoInteractions(systemScopes);
    }

    @Test
    void combinedModeRequiresTheSystemScopeServiceForAProtectedDataset() {
        properties.setRoleMergeMode(RoleMergeMode.BY_DIMENSION);
        when(mapper.selectByDatasetId(1L, 81L)).thenReturn(enabledScope());
        try (var ignored = ExecutionIdentityContextHolder.open(member())) {
            assertThatThrownBy(() -> scopes.buildCondition(dataset, dialect)).isInstanceOf(BusinessException.class)
                    .hasMessageContaining("系统数据范围服务");
        }
    }

    @Test
    void combinedModeDeniesAnotherTenantsDatasetBeforeLoadingItsSettings() {
        properties.setRoleMergeMode(RoleMergeMode.BY_DIMENSION);
        dataset.setTenantId(2L);
        try (var ignored = ExecutionIdentityContextHolder.open(member())) {
            assertThat(scopes.buildCondition(dataset, dialect).getConditionSql()).isEqualTo("AND 1 = 0");
        }
        verifyNoInteractions(mapper, systemScopes);
    }

    private DataDatasetRowScope enabledScope() {
        DataDatasetRowScope scope = new DataDatasetRowScope();
        scope.setEnabled(1);
        scope.setTenantColumn("tenant_id");
        scope.setOrgColumn("department_id");
        return scope;
    }

    private ExecutionIdentity member() {
        LoginUser user = new LoginUser();
        user.setUserId(24L);
        user.setTenantId(1L);
        user.setUserType(2);
        user.setRoleIds(List.of(31L));
        user.setActiveOrgId(73L);
        return new ExecutionIdentity(user, "USER", 24L, null, 1L, "test", "token", Set.of());
    }
}
