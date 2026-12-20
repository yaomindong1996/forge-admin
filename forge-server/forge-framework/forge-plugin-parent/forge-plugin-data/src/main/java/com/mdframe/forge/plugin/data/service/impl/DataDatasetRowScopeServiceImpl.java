package com.mdframe.forge.plugin.data.service.impl;

import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.mdframe.forge.plugin.data.dto.DataDatasetRowScopeDTO;
import com.mdframe.forge.plugin.data.entity.DataDataset;
import com.mdframe.forge.plugin.data.entity.DataDatasetRowScope;
import com.mdframe.forge.plugin.data.enums.DataDatasetRowScopeStrategyEnum;
import com.mdframe.forge.plugin.data.enums.DataDatasetRowScopeTypeEnum;
import com.mdframe.forge.plugin.data.mapper.DataDatasetRowScopeMapper;
import com.mdframe.forge.plugin.data.service.impl.DatasetRowScopeSql.Predicate;
import com.mdframe.forge.plugin.data.service.DataDatasetRowScopeService;
import com.mdframe.forge.plugin.data.support.DataDatasetRowScopeCondition;
import com.mdframe.forge.plugin.data.support.DbDialect;
import com.mdframe.forge.starter.core.exception.BusinessException;
import com.mdframe.forge.starter.core.session.LoginUser;
import com.mdframe.forge.starter.core.session.SessionHelper;
import com.mdframe.forge.starter.core.enums.EnableStatus;
import com.mdframe.forge.starter.datascope.config.DataScopeProperties;
import com.mdframe.forge.starter.datascope.config.DataScopeProperties.RoleMergeMode;
import com.mdframe.forge.starter.datascope.context.DataScopeContext;
import com.mdframe.forge.starter.datascope.service.IDataScopeService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
@EnableConfigurationProperties(DataScopeProperties.class)
public class DataDatasetRowScopeServiceImpl extends ServiceImpl<DataDatasetRowScopeMapper, DataDatasetRowScope>
        implements DataDatasetRowScopeService {

    private static final String DEFAULT_SCOPE_MODE = "SYSTEM_DATA_SCOPE";

    private final DataDatasetRowScopeMapper rowScopeMapper;
    private final DataScopeProperties dataScopeProperties;
    private final ObjectProvider<IDataScopeService> systemDataScopes;

    @Override
    public DataDatasetRowScope getByDatasetId(Long datasetId) {
        return rowScopeMapper.selectByDatasetId(SessionHelper.getTenantId(), datasetId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveDatasetRowScope(Long datasetId, DataDatasetRowScopeDTO dto) {
        if (usesSystemCombination() && dto != null && EnableStatus.ENABLED.matches(dto.getEnabled())) {
            DatasetRowScopeSql.requireColumn(dto.getTenantColumn(), "租户字段");
        }
        rowScopeMapper.deleteByDatasetId(SessionHelper.getTenantId(), datasetId);
        if (dto == null) {
            return;
        }
        DataDatasetRowScope entity = convertToEntity(datasetId, dto);
        save(entity);
    }

    @Override
    public void deleteDatasetRowScope(Long datasetId) {
        rowScopeMapper.deleteByDatasetId(SessionHelper.getTenantId(), datasetId);
    }

    @Override
    public DataDatasetRowScopeCondition buildCondition(DataDataset dataset, DbDialect dialect) {
        if (dataset == null || dialect == null) {
            return DataDatasetRowScopeCondition.disabled();
        }
        LoginUser loginUser = SessionHelper.getLoginUser();
        boolean useCombination = usesSystemCombination();
        if (useCombination && !matchesDatasetTenant(dataset, loginUser)) {
            return Predicate.condition(Predicate.denyAll());
        }
        DataDatasetRowScope rowScope = getByDatasetId(dataset.getId());
        if (rowScope == null || !EnableStatus.ENABLED.matches(rowScope.getEnabled())) {
            return DataDatasetRowScopeCondition.disabled();
        }
        if (loginUser == null || loginUser.getUserId() == null) {
            return Predicate.condition(Predicate.denyAll());
        }
        if (useCombination) {
            return buildSystemCondition(rowScope, dialect, loginUser);
        }
        return buildLegacyCondition(rowScope, dialect, loginUser);
    }

    private boolean usesSystemCombination() {
        return dataScopeProperties.getRoleMergeMode() == RoleMergeMode.BY_DIMENSION;
    }

    private boolean matchesDatasetTenant(DataDataset dataset, LoginUser loginUser) {
        return loginUser != null && loginUser.getTenantId() != null
                && Objects.equals(dataset.getTenantId(), loginUser.getTenantId());
    }

    private DataDatasetRowScopeCondition buildSystemCondition(DataDatasetRowScope rowScope, DbDialect dialect,
                                                              LoginUser loginUser) {
        IDataScopeService service = systemDataScopes.getIfAvailable();
        if (service == null) {
            throw new BusinessException("数据集按维度合并需要启用系统数据范围服务");
        }
        DataScopeContext context = service.resolveUserDataScope(loginUser, null);
        if (context == null || !Objects.equals(loginUser.getUserId(), context.getUserId())
                || !Objects.equals(loginUser.getTenantId(), context.getTenantId())) {
            return Predicate.condition(Predicate.denyAll());
        }
        return new DatasetSystemRowScope(rowScope, new DatasetRowScopeSql(dialect, true), context, service,
                rowScopeMapper::selectRegionAndDirectChildCodes).build();
    }

    private DataDatasetRowScopeCondition buildLegacyCondition(DataDatasetRowScope rowScope, DbDialect dialect,
                                                             LoginUser loginUser) {
        DataDatasetRowScopeTypeEnum scopeType = resolveScopeType(loginUser);
        if (scopeType == DataDatasetRowScopeTypeEnum.ALL || loginUser.isAdmin()) {
            return DataDatasetRowScopeCondition.disabled();
        }
        DatasetRowScopeSql sql = new DatasetRowScopeSql(dialect, false);
        Predicate predicate = switch (scopeType) {
            case TENANT_ALL, TENANT_ALL_LEGACY -> isBlank(rowScope.getTenantColumn()) ? null
                    : sql.equal(rowScope.getTenantColumn(), "租户字段", "__scopeTenantId", loginUser.getTenantId());
            case ORG, ORG_AND_CHILD -> sql.in(rowScope.getOrgColumn(), "组织字段", "__scopeOrg",
                    legacyOrgIds(scopeType, loginUser));
            case CUSTOM -> buildCustomOrganizationScope(rowScope, dialect, loginUser);
            case SELF -> sql.equal(rowScope.getUserColumn(), "用户字段", "__scopeUserId", loginUser.getUserId());
            case REGION -> buildLegacyRegionScope(rowScope, sql, loginUser);
            case ALL -> null;
        };
        return Predicate.condition(predicate);
    }

    private Predicate buildCustomOrganizationScope(DataDatasetRowScope rowScope, DbDialect dialect, LoginUser loginUser) {
        DatasetRowScopeSql sql = new DatasetRowScopeSql(dialect, true);
        return Predicate.and(
                sql.equal(rowScope.getTenantColumn(), "租户字段", "__scopeTenantId", loginUser.getTenantId()),
                sql.in(rowScope.getOrgColumn(), "组织字段", "__scopeOrg",
                        rowScopeMapper.selectCustomOrgIds(loginUser.getTenantId(), loginUser.getRoleIds())));
    }

    private DataDatasetRowScope convertToEntity(Long datasetId, DataDatasetRowScopeDTO dto) {
        DataDatasetRowScope entity = new DataDatasetRowScope();
        entity.setTenantId(SessionHelper.getTenantId());
        entity.setDatasetId(datasetId);
        entity.setEnabled(dto.getEnabled() != null ? dto.getEnabled() : EnableStatus.DISABLED.getCode());
        entity.setScopeMode(isBlank(dto.getScopeMode()) ? DEFAULT_SCOPE_MODE : dto.getScopeMode());
        entity.setTenantColumn(trimToNull(dto.getTenantColumn()));
        entity.setOrgColumn(trimToNull(dto.getOrgColumn()));
        entity.setUserColumn(trimToNull(dto.getUserColumn()));
        entity.setRegionColumn(trimToNull(dto.getRegionColumn()));
        entity.setRegionStrategy(DataDatasetRowScopeStrategyEnum.getByCode(dto.getRegionStrategy()).getCode());
        entity.setRemark(dto.getRemark());
        entity.setCreateBy(SessionHelper.getUserId());
        entity.setCreateDept(SessionHelper.getActiveOrgId());
        entity.setUpdateBy(SessionHelper.getUserId());
        return entity;
    }

    private DataDatasetRowScopeTypeEnum resolveScopeType(LoginUser loginUser) {
        if (loginUser.isTenantAdmin()) {
            return DataDatasetRowScopeTypeEnum.TENANT_ALL;
        }
        List<Long> roleIds = loginUser.getRoleIds();
        if (roleIds == null || roleIds.isEmpty()) {
            return DataDatasetRowScopeTypeEnum.SELF;
        }
        Integer minDataScope = rowScopeMapper.selectMinDataScope(loginUser.getTenantId(), roleIds);
        return DataDatasetRowScopeTypeEnum.getByCode(minDataScope);
    }

    private Iterable<Long> legacyOrgIds(DataDatasetRowScopeTypeEnum type, LoginUser loginUser) {
        List<Long> orgIds = loginUser.getActiveOrgId() == null ? List.of() : List.of(loginUser.getActiveOrgId());
        return type == DataDatasetRowScopeTypeEnum.ORG_AND_CHILD && !orgIds.isEmpty()
                ? rowScopeMapper.selectOrgAndChildIds(loginUser.getTenantId(), orgIds) : orgIds;
    }

    private Predicate buildLegacyRegionScope(DataDatasetRowScope rowScope, DatasetRowScopeSql sql, LoginUser loginUser) {
        DatasetRowScopeSql.requireColumn(rowScope.getRegionColumn(), "行政区划字段");
        if (isBlank(loginUser.getRegionCode())) {
            return Predicate.denyAll();
        }
        Integer regionLevel = loginUser.getRegionLevel();
        if (regionLevel != null && regionLevel <= 1) {
            return null;
        }
        return sql.in(rowScope.getRegionColumn(), "行政区划字段", "__scopeRegion",
                resolveRegionCodes(rowScope, loginUser.getRegionCode()));
    }

    private List<String> resolveRegionCodes(DataDatasetRowScope rowScope, String regionCode) {
        DataDatasetRowScopeStrategyEnum strategy = DataDatasetRowScopeStrategyEnum.getByCode(rowScope.getRegionStrategy());
        return switch (strategy) {
            case SELF -> List.of(regionCode);
            case SELF_AND_CHILDREN -> rowScopeMapper.selectRegionAndDirectChildCodes(regionCode);
            case SELF_AND_DESCENDANTS -> rowScopeMapper.selectRegionAndDescendantCodes(regionCode);
        };
    }

    private String trimToNull(String value) {
        return isBlank(value) ? null : value.trim();
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
