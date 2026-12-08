package com.mdframe.forge.starter.datascope.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.dynamic.datasource.toolkit.DynamicDataSourceContextHolder;
import com.mdframe.forge.starter.core.context.ExecutionIdentityContextHolder;
import com.mdframe.forge.starter.core.session.LoginUser;
import com.mdframe.forge.starter.core.session.SessionHelper;
import com.mdframe.forge.starter.datascope.config.DataScopeProperties;
import com.mdframe.forge.starter.datascope.context.DataScopeContext;
import com.mdframe.forge.starter.datascope.entity.SysDataScopeConfig;
import com.mdframe.forge.starter.datascope.entity.SysRoleDataScope;
import com.mdframe.forge.starter.datascope.entity.SysRoleModuleDataScope;
import com.mdframe.forge.starter.datascope.event.DataScopeCacheRefreshedEvent;
import com.mdframe.forge.starter.datascope.enums.DataScopeType;
import com.mdframe.forge.starter.datascope.mapper.DataScopeOrgMapper;
import com.mdframe.forge.starter.datascope.mapper.DataScopeRegionMapper;
import com.mdframe.forge.starter.datascope.mapper.DataScopeRoleMapper;
import com.mdframe.forge.starter.datascope.mapper.SysDataScopeConfigMapper;
import com.mdframe.forge.starter.datascope.mapper.SysRoleDataScopeMapper;
import com.mdframe.forge.starter.datascope.mapper.SysRoleModuleDataScopeMapper;
import com.mdframe.forge.starter.datascope.model.DataScopeOrgInfo;
import com.mdframe.forge.starter.datascope.model.DataScopeRegionInfo;
import com.mdframe.forge.starter.datascope.model.DataScopeResolution;
import com.mdframe.forge.starter.datascope.model.DataScopeResolution.Kind;
import com.mdframe.forge.starter.datascope.model.DataScopeResolution.Source;
import com.mdframe.forge.starter.datascope.model.DataScopeRoleInfo;
import com.mdframe.forge.starter.datascope.service.IDataScopeService;
import com.mdframe.forge.starter.tenant.context.TenantContextHolder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/**
 * 数据权限服务实现。
 *
 * <p>数据权限配置、角色、组织和行政区划属于 Forge 平台控制面元数据，始终从主库加载到内存快照。
 * 业务库查询期间只读取内存快照，避免 dynamic-datasource 切到租户业务库后继续访问 sys_* 平台表。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DataScopeServiceImpl implements IDataScopeService {

    private final SysDataScopeConfigMapper dataScopeConfigMapper;
    private final DataScopeRoleMapper roleMapper;
    private final DataScopeOrgMapper orgMapper;
    private final SysRoleDataScopeMapper roleDataScopeMapper;
    private final SysRoleModuleDataScopeMapper roleModuleDataScopeMapper;
    private final DataScopeRegionMapper regionMapper;
    private final DataScopeProperties properties;
    private final ApplicationEventPublisher eventPublisher;

    private final Object metadataRefreshMonitor = new Object();

    private volatile boolean metadataLoaded = false;
    // 刷新后一次替换完整快照，避免并发查询读到只更新了一半的规则和角色映射。
    private volatile MetadataSnapshot metadataSnapshot = new MetadataSnapshot(
            Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), Map.of());

    @EventListener(ApplicationReadyEvent.class)
    public void warmUpDataScopeMetadata() {
        try {
            reloadLocalDataScopeCache();
        } catch (Exception e) {
            metadataLoaded = false;
            log.error("数据权限平台元数据预热失败，后续首次使用时将重试", e);
        }
    }

    @Override
    public DataScopeContext getCurrentUserDataScope() {
        return getCurrentUserDataScope(null);
    }

    @Override
    public DataScopeContext getCurrentUserDataScope(String moduleCode) {
        LoginUser loginUser = ExecutionIdentityContextHolder.current()
                .map(identity -> identity.loginUser())
                .orElse(null);
        if (loginUser == null) {
            try {
                if (!StpUtil.isLogin()) {
                    return null;
                }
                loginUser = SessionHelper.getLoginUser();
            } catch (Exception e) {
                // 流程 Redis 回调等非 Web 线程无法取 HttpServletRequest，按无登录用户处理。
                log.debug("非 Web 上下文无法解析登录用户数据权限: {}", e.getMessage());
                return null;
            }
        }
        return loginUser == null ? null : resolveUserDataScope(loginUser, moduleCode);
    }

    @Override
    public DataScopeContext resolveUserDataScope(LoginUser loginUser, String moduleCode) {
        return resolveUserDataScope(loginUser, moduleCode, null);
    }

    @Override
    public DataScopeResolution explainUserDataScope(LoginUser loginUser, String moduleCode) {
        List<Source> sources = new ArrayList<>();
        DataScopeContext context = resolveUserDataScope(loginUser, moduleCode, sources);
        return new DataScopeResolution(context, sources);
    }

    private DataScopeContext resolveUserDataScope(LoginUser loginUser, String moduleCode, List<Source> sources) {
        if (loginUser == null) {
            return null;
        }

        DataScopeContext context = new DataScopeContext();
        context.setUserId(loginUser.getUserId());
        context.setTenantId(loginUser.getTenantId());
        fillActiveOrgInfo(context, loginUser);
        fillRegionInfo(context, loginUser);
        if (loginUser.isAdmin() || loginUser.isTenantAdmin()) {
            context.setMinDataScope((loginUser.isAdmin() ? DataScopeType.ALL : DataScopeType.TENANT_ALL).getCode());
            addSource(sources, Kind.USER_TYPE);
            return context;
        }

        List<Long> roleIds = loginUser.getRoleIds();
        if (roleIds == null || roleIds.isEmpty()) {
            context.setMinDataScope(DataScopeType.SELF.getCode());
            addSource(sources, Kind.PERSONAL_FALLBACK);
            return context;
        }

        ensureMetadataLoaded();
        MetadataSnapshot snapshot = metadataSnapshot;
        context.setRoleIds(roleIds);
        resolveRoleScopes(context, moduleCode, snapshot, sources);
        return context;
    }

    private void resolveRoleScopes(DataScopeContext context, String moduleCode, MetadataSnapshot snapshot,
                                   List<Source> sources) {
        boolean combine = properties.getRoleMergeMode() == DataScopeProperties.RoleMergeMode.BY_DIMENSION;
        List<Long> contributingRoles = RoleDataScopeSelection.resolve(context,
                roleId -> resolveEffectiveDataScope(roleId, moduleCode, snapshot),
                roleId -> snapshot.customOrgIdsByRoleId().getOrDefault(roleId, Set.of()), combine);
        if (sources == null) {
            return;
        }
        if (contributingRoles.isEmpty()) {
            addSource(sources, Kind.PERSONAL_FALLBACK);
            return;
        }
        contributingRoles.stream().map(roleId -> explainRoleScope(roleId, moduleCode, snapshot))
                .forEach(sources::add);
    }

    private void addSource(List<Source> sources, Kind kind) {
        if (sources != null) {
            sources.add(new Source(kind));
        }
    }

    private Source explainRoleScope(Long roleId, String moduleCode, MetadataSnapshot snapshot) {
        if (moduleScope(roleId, moduleCode, snapshot) == null) {
            return new Source(Kind.ROLE_DEFAULT, roleId, null);
        }
        DataScopeType roleDefault = DataScopeType.getByRoleDataScope(snapshot.roleDataScopeByRoleId().get(roleId));
        return new Source(Kind.PAGE_OVERRIDE, roleId, roleDefault);
    }

    private void fillActiveOrgInfo(DataScopeContext context, LoginUser loginUser) {
        Long activeOrgId = loginUser.getActiveOrgId();
        context.setActiveOrgId(activeOrgId);
        context.setOrgIds(activeOrgId == null ? Collections.emptyList() : List.of(activeOrgId));
    }

    private void fillRegionInfo(DataScopeContext context, LoginUser loginUser) {
        context.setRegionCode(loginUser.getRegionCode());
        context.setRegionLevel(loginUser.getRegionLevel());
        context.setRegionAncestors(loginUser.getRegionAncestors());
    }

    private Integer resolveEffectiveDataScope(Long roleId, String moduleCode, MetadataSnapshot snapshot) {
        if (roleId == null || !snapshot.roleDataScopeByRoleId().containsKey(roleId)) {
            return null;
        }
        Integer override = moduleScope(roleId, moduleCode, snapshot);
        if (override != null) {
            return override;
        }
        Integer defaultScope = snapshot.roleDataScopeByRoleId().get(roleId);
        DataScopeType type = DataScopeType.getByRoleDataScope(defaultScope);
        return type == DataScopeType.ALL || type == DataScopeType.TENANT_ALL ? null : defaultScope;
    }

    private Integer moduleScope(Long roleId, String moduleCode, MetadataSnapshot snapshot) {
        if (StrUtil.isBlank(moduleCode)) {
            return null;
        }
        return snapshot.roleModuleDataScopesByRoleId().getOrDefault(roleId, Map.of()).get(moduleCode);
    }

    @Override
    public SysDataScopeConfig getDataScopeConfig(String mapperId) {
        if (StrUtil.isBlank(mapperId)) {
            return null;
        }
        ensureMetadataLoaded();

        MetadataSnapshot snapshot = metadataSnapshot;
        Long tenantId = resolveCurrentTenantId();
        if (tenantId != null) {
            SysDataScopeConfig tenantConfig = snapshot.tenantConfigByMapper().get(buildConfigKey(tenantId, mapperId));
            if (tenantConfig != null) {
                return tenantConfig;
            }
        }
        return snapshot.defaultConfigByMapper().get(mapperId);
    }

    @Override
    public Set<Long> getOrgAndChildIds(List<Long> orgIds) {
        if (orgIds == null || orgIds.isEmpty()) {
            return Collections.emptySet();
        }
        ensureMetadataLoaded();

        Set<Long> allOrgIds = new LinkedHashSet<>();
        for (Long orgId : orgIds) {
            if (orgId == null) {
                continue;
            }
            Set<Long> cached = metadataSnapshot.orgAndChildIdsByOrgId().get(orgId);
            if (cached != null && !cached.isEmpty()) {
                allOrgIds.addAll(cached);
            } else {
                allOrgIds.add(orgId);
            }
        }
        return Collections.unmodifiableSet(allOrgIds);
    }

    @Override
    public Set<String> getRegionAndChildCodes(String regionCode) {
        if (StrUtil.isBlank(regionCode)) {
            return Collections.emptySet();
        }
        ensureMetadataLoaded();

        Set<String> cached = metadataSnapshot.regionAndChildCodesByCode().get(regionCode);
        if (cached != null && !cached.isEmpty()) {
            return cached;
        }
        return Collections.singleton(regionCode);
    }

    @Override
    public void refreshDataScopeCache() {
        reloadLocalDataScopeCache();
        eventPublisher.publishEvent(new DataScopeCacheRefreshedEvent());
    }

    /** 启动、远端通知和首次查询只加载本地快照，不再次广播。 */
    public void reloadLocalDataScopeCache() {
        synchronized (metadataRefreshMonitor) {
            MetadataSnapshot snapshot;
            try {
                snapshot = executeOnMetadataDatasource(this::loadMetadataSnapshot);
            } catch (RuntimeException exception) {
                metadataLoaded = false;
                throw exception;
            }
            metadataSnapshot = snapshot;
            metadataLoaded = true;
            log.info("数据权限平台元数据缓存已刷新: configs={}, roles={}, customRoles={}, moduleOverrides={}, orgs={}, regions={}",
                    snapshot.tenantConfigByMapper().size(), snapshot.roleDataScopeByRoleId().size(), snapshot.customOrgIdsByRoleId().size(),
                    snapshot.roleModuleDataScopesByRoleId().size(), snapshot.orgAndChildIdsByOrgId().size(), snapshot.regionAndChildCodesByCode().size());
        }
    }

    private void ensureMetadataLoaded() {
        if (metadataLoaded) {
            return;
        }
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("数据权限平台元数据缓存未初始化，不能在业务事务中加载");
        }
        reloadLocalDataScopeCache();
    }

    private MetadataSnapshot loadMetadataSnapshot() {
        List<SysDataScopeConfig> configs = dataScopeConfigMapper.selectRuntimeConfigs();
        List<DataScopeRoleInfo> roles = roleMapper.selectActiveRoleDataScopes();
        List<SysRoleDataScope> roleDataScopes = roleDataScopeMapper.selectAllRoleDataScopes();
        List<SysRoleModuleDataScope> roleModuleDataScopes = roleModuleDataScopeMapper.selectAllRoleModuleDataScopes();
        List<DataScopeOrgInfo> orgs = orgMapper.selectAllOrgAncestors();
        List<DataScopeRegionInfo> regions = regionMapper.selectAllRegions();

        return new MetadataSnapshot(
                buildTenantConfigMap(configs),
                buildDefaultConfigMap(configs),
                buildRoleDataScopeMap(roles),
                buildCustomOrgMap(roleDataScopes),
                buildRoleModuleDataScopeMap(roleModuleDataScopes),
                buildOrgChildMap(orgs),
                buildRegionChildMap(regions)
        );
    }

    private Map<String, SysDataScopeConfig> buildTenantConfigMap(List<SysDataScopeConfig> configs) {
        Map<String, SysDataScopeConfig> result = new HashMap<>();
        if (configs == null) {
            return Collections.emptyMap();
        }
        for (SysDataScopeConfig config : configs) {
            if (config == null || config.getTenantId() == null || StrUtil.isBlank(config.getMapperMethod())) {
                continue;
            }
            result.putIfAbsent(buildConfigKey(config.getTenantId(), config.getMapperMethod()), config);
        }
        return Collections.unmodifiableMap(result);
    }

    private Map<String, SysDataScopeConfig> buildDefaultConfigMap(List<SysDataScopeConfig> configs) {
        Map<String, SysDataScopeConfig> result = new HashMap<>();
        if (configs == null) {
            return Collections.emptyMap();
        }
        Long defaultTenantId = properties.getDefaultConfigTenantId();
        for (SysDataScopeConfig config : configs) {
            if (config == null || StrUtil.isBlank(config.getMapperMethod())) {
                continue;
            }
            if (config.getTenantId() == null || Objects.equals(config.getTenantId(), defaultTenantId)) {
                result.putIfAbsent(config.getMapperMethod(), config);
            }
        }
        return Collections.unmodifiableMap(result);
    }

    private Map<Long, Integer> buildRoleDataScopeMap(List<DataScopeRoleInfo> roles) {
        Map<Long, Integer> result = new HashMap<>();
        if (roles == null) {
            return Collections.emptyMap();
        }
        for (DataScopeRoleInfo role : roles) {
            if (role == null || role.getRoleId() == null) {
                continue;
            }
            result.put(role.getRoleId(), role.getDataScope());
        }
        return Collections.unmodifiableMap(result);
    }

    private Map<Long, Set<Long>> buildCustomOrgMap(List<SysRoleDataScope> roleDataScopes) {
        Map<Long, Set<Long>> mutable = new HashMap<>();
        if (roleDataScopes != null) {
            for (SysRoleDataScope item : roleDataScopes) {
                if (item == null || item.getRoleId() == null || item.getOrgId() == null) {
                    continue;
                }
                mutable.computeIfAbsent(item.getRoleId(), key -> new LinkedHashSet<>()).add(item.getOrgId());
            }
        }
        return unmodifiableNestedLongMap(mutable);
    }

    private Map<Long, Map<String, Integer>> buildRoleModuleDataScopeMap(List<SysRoleModuleDataScope> roleModuleDataScopes) {
        Map<Long, Map<String, Integer>> mutable = new HashMap<>();
        if (roleModuleDataScopes != null) {
            for (SysRoleModuleDataScope item : roleModuleDataScopes) {
                if (item == null || item.getRoleId() == null || StrUtil.isBlank(item.getModuleCode()) || item.getDataScope() == null) {
                    continue;
                }
                mutable.computeIfAbsent(item.getRoleId(), key -> new HashMap<>())
                        .put(item.getModuleCode(), item.getDataScope());
            }
        }
        Map<Long, Map<String, Integer>> result = new HashMap<>();
        mutable.forEach((roleId, moduleMap) -> result.put(roleId, Collections.unmodifiableMap(new HashMap<>(moduleMap))));
        return Collections.unmodifiableMap(result);
    }

    private Map<Long, Set<Long>> buildOrgChildMap(List<DataScopeOrgInfo> orgs) {
        Map<Long, Set<Long>> mutable = new HashMap<>();
        if (orgs != null) {
            for (DataScopeOrgInfo org : orgs) {
                if (org == null || org.getOrgId() == null) {
                    continue;
                }
                mutable.computeIfAbsent(org.getOrgId(), key -> new LinkedHashSet<>()).add(org.getOrgId());
                for (Long ancestorId : parseAncestorIds(org.getAncestors())) {
                    mutable.computeIfAbsent(ancestorId, key -> new LinkedHashSet<>()).add(org.getOrgId());
                }
            }
        }
        return unmodifiableNestedLongMap(mutable);
    }

    private Map<String, Set<String>> buildRegionChildMap(List<DataScopeRegionInfo> regions) {
        Map<String, List<String>> adjacency = new HashMap<>();
        Set<String> allCodes = new LinkedHashSet<>();
        if (regions != null) {
            for (DataScopeRegionInfo region : regions) {
                if (region == null || StrUtil.isBlank(region.getCode())) {
                    continue;
                }
                String code = region.getCode();
                allCodes.add(code);
                if (StrUtil.isNotBlank(region.getParentCode())) {
                    adjacency.computeIfAbsent(region.getParentCode(), key -> new ArrayList<>()).add(code);
                }
            }
        }

        Map<String, Set<String>> mutable = new HashMap<>();
        for (String code : allCodes) {
            mutable.put(code, collectRegionDescendants(code, adjacency));
        }
        // 父编码可能尚未单独入库（脏数据/半截树），仍保证能查到已登记的直属及以下节点
        for (String parentCode : adjacency.keySet()) {
            if (StrUtil.isBlank(parentCode) || mutable.containsKey(parentCode)) {
                continue;
            }
            mutable.put(parentCode, collectRegionDescendants(parentCode, adjacency));
        }
        return unmodifiableNestedStringMap(mutable);
    }

    /**
     * 收集区划自身及全部子孙编码（BFS），支持省→市→县→街→村多级展开。
     */
    private Set<String> collectRegionDescendants(String rootCode, Map<String, List<String>> adjacency) {
        Set<String> result = new LinkedHashSet<>();
        if (StrUtil.isBlank(rootCode)) {
            return result;
        }
        ArrayList<String> queue = new ArrayList<>();
        queue.add(rootCode);
        int index = 0;
        while (index < queue.size()) {
            String current = queue.get(index++);
            if (!result.add(current)) {
                continue;
            }
            List<String> children = adjacency.get(current);
            if (children == null || children.isEmpty()) {
                continue;
            }
            for (String child : children) {
                if (StrUtil.isNotBlank(child) && !result.contains(child)) {
                    queue.add(child);
                }
            }
        }
        return result;
    }

    private List<Long> parseAncestorIds(String ancestors) {
        if (StrUtil.isBlank(ancestors)) {
            return Collections.emptyList();
        }
        List<Long> ids = new ArrayList<>();
        for (String item : ancestors.split(",")) {
            if (StrUtil.isBlank(item)) {
                continue;
            }
            try {
                ids.add(Long.valueOf(item.trim()));
            } catch (NumberFormatException e) {
                log.debug("数据权限组织 ancestors 存在非数字节点: {}", item);
            }
        }
        return ids;
    }

    private Long resolveCurrentTenantId() {
        Long tenantId = TenantContextHolder.getTenantId();
        if (tenantId != null) {
            return tenantId;
        }
        try {
            return Optional.ofNullable(SessionHelper.getLoginUser())
                    .map(LoginUser::getTenantId)
                    .orElse(null);
        } catch (Exception ignored) {
            return null;
        }
    }

    private <T> T executeOnMetadataDatasource(Supplier<T> supplier) {
        String metadataDatasource = properties.getMetadataDatasource();
        if (StrUtil.isBlank(metadataDatasource)) {
            return TenantContextHolder.executeIgnore(supplier);
        }
        DynamicDataSourceContextHolder.push(metadataDatasource);
        try {
            return TenantContextHolder.executeIgnore(supplier);
        } finally {
            DynamicDataSourceContextHolder.poll();
        }
    }

    private String buildConfigKey(Long tenantId, String mapperId) {
        return tenantId + ":" + mapperId;
    }

    private Map<Long, Set<Long>> unmodifiableNestedLongMap(Map<Long, Set<Long>> source) {
        Map<Long, Set<Long>> result = new HashMap<>();
        source.forEach((key, value) -> result.put(key, Collections.unmodifiableSet(new LinkedHashSet<>(value))));
        return Collections.unmodifiableMap(result);
    }

    private Map<String, Set<String>> unmodifiableNestedStringMap(Map<String, Set<String>> source) {
        Map<String, Set<String>> result = new HashMap<>();
        source.forEach((key, value) -> result.put(key, Collections.unmodifiableSet(new LinkedHashSet<>(value))));
        return Collections.unmodifiableMap(result);
    }

    private record MetadataSnapshot(
            Map<String, SysDataScopeConfig> tenantConfigByMapper,
            Map<String, SysDataScopeConfig> defaultConfigByMapper,
            Map<Long, Integer> roleDataScopeByRoleId,
            Map<Long, Set<Long>> customOrgIdsByRoleId,
            Map<Long, Map<String, Integer>> roleModuleDataScopesByRoleId,
            Map<Long, Set<Long>> orgAndChildIdsByOrgId,
            Map<String, Set<String>> regionAndChildCodesByCode) {
    }
}
