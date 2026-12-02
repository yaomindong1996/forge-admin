package com.mdframe.forge.starter.datascope.service.impl;

import com.mdframe.forge.starter.core.session.SessionHelper;
import com.mdframe.forge.starter.tenant.context.TenantContextHolder;
import com.mdframe.forge.starter.datascope.entity.SysFieldAccessPolicy;
import com.mdframe.forge.starter.datascope.entity.SysRoleFieldPermission;
import com.mdframe.forge.starter.datascope.event.DataScopeCacheRefreshedEvent;
import com.mdframe.forge.starter.datascope.mapper.SysFieldAccessPolicyMapper;
import com.mdframe.forge.starter.datascope.mapper.SysRoleFieldPermissionMapper;
import com.mdframe.forge.starter.datascope.model.FieldAccessLevel;
import com.mdframe.forge.starter.datascope.model.FieldAclDecision;
import com.mdframe.forge.starter.datascope.model.RoleFieldAccess;
import com.mdframe.forge.starter.datascope.model.RoleFieldAccess.MaskType;
import com.mdframe.forge.starter.datascope.service.IFieldPermissionService;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import cn.hutool.core.util.StrUtil;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 字段权限运行时服务：内存快照 + 与 DataScope 同通道刷新事件。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FieldPermissionServiceImpl implements IFieldPermissionService {

    public static final String MODE_OPEN = "OPEN";
    public static final String MODE_RESTRICTED = "RESTRICTED";
    public static final String ACTION_HIDE = "HIDE";
    public static final String ACTION_MASK = "MASK";

    private final SysFieldAccessPolicyMapper policyMapper;
    private final SysRoleFieldPermissionMapper rolePermissionMapper;
    private final ApplicationEventPublisher eventPublisher;

    private volatile Snapshot snapshot = Snapshot.empty();

    @PostConstruct
    public void warmUp() {
        reloadLocalCache();
    }

    @Override
    public FieldAclDecision resolve(String objectCode) {
        return resolve(SessionHelper.getTenantId(), objectCode, SessionHelper.getRoleIds());
    }

    @Override
    public FieldAclDecision resolve(String objectCode, Collection<Long> roleIds) {
        return resolve(SessionHelper.getTenantId(), objectCode, roleIds);
    }

    @Override
    public FieldAclDecision resolve(Long tenantId, String objectCode, Collection<Long> roleIds) {
        if (StrUtil.isBlank(objectCode)) {
            return FieldAclDecision.empty();
        }
        Long effectiveTenant = tenantId == null ? 1L : tenantId;
        String code = objectCode.trim();
        Snapshot snap = this.snapshot;
        List<SysFieldAccessPolicy> policies = snap.policiesByTenantObject
                .getOrDefault(key(effectiveTenant, code), List.of());
        if (policies.isEmpty() && effectiveTenant != 1L) {
            policies = snap.policiesByTenantObject.getOrDefault(key(1L, code), List.of());
        }
        Set<Long> roles = roleIds == null ? Set.of() : new HashSet<>(roleIds);
        Map<String, GrantAgg> currentGrants = snap.grantsByTenantObject
                .getOrDefault(key(effectiveTenant, code), Map.of());
        Map<String, GrantAgg> legacyGrants = currentGrants.values().stream().anyMatch(GrantAgg::hasLegacyGrants)
                || effectiveTenant == 1L
                ? currentGrants : snap.grantsByTenantObject.getOrDefault(key(1L, code), Map.of());

        FieldAclDecision decision = FieldAclDecision.empty();
        Map<String, SysFieldAccessPolicy> policyByField = new HashMap<>();
        for (SysFieldAccessPolicy policy : policies) {
            if (StrUtil.isBlank(policy.getFieldCode())) {
                continue;
            }
            String field = policy.getFieldCode().trim();
            policyByField.put(field, policy);
            FieldAccessLevel level = resolveLegacyLevel(policy, legacyGrants.get(field), roles);
            decision.setAccess(field, level, level == FieldAccessLevel.MASKED ? legacyMask(field, policy) : null);
        }
        currentGrants.forEach((field, grants) -> applyRoleAccess(decision, field, grants, roles, policyByField.get(field)));
        return decision;
    }

    private static FieldAccessLevel resolveLegacyLevel(SysFieldAccessPolicy policy, GrantAgg grants, Set<Long> roles) {
        if (MODE_OPEN.equals(normalizeMode(policy.getMode()))
                || grants != null && !Collections.disjoint(grants.editRoles, roles)) {
            return FieldAccessLevel.EDITABLE;
        }
        if (grants != null && !Collections.disjoint(grants.viewRoles, roles)) {
            return FieldAccessLevel.READ_ONLY;
        }
        return ACTION_MASK.equals(normalizeAction(policy.getUnauthorizedAction()))
                ? FieldAccessLevel.MASKED : FieldAccessLevel.HIDDEN;
    }

    private static void applyRoleAccess(FieldAclDecision decision, String field, GrantAgg grants, Set<Long> roles,
                                        SysFieldAccessPolicy policy) {
        List<RoleFieldAccess> applicable = roles.stream().map(grants.accessByRole::get).filter(Objects::nonNull).toList();
        FieldAccessLevel level = applicable.stream().map(RoleFieldAccess::level)
                .min(FieldAccessLevel::compareTo).orElse(FieldAccessLevel.INHERIT);
        if (level != FieldAccessLevel.INHERIT) {
            decision.setAccess(field, level, level == FieldAccessLevel.MASKED ? roleMask(field, applicable, policy) : null);
        }
    }

    private static FieldAclDecision.MaskRule roleMask(String field, List<RoleFieldAccess> applicable,
                                                       SysFieldAccessPolicy policy) {
        FieldAclDecision.MaskRule fallback = legacyMask(field, policy);
        List<FieldAclDecision.MaskRule> masks = applicable.stream()
                .filter(access -> access.level() == FieldAccessLevel.MASKED)
                .map(access -> access.maskRule() == null ? fallback : mask(field, access.maskRule().name(), access.maskPattern()))
                .distinct().limit(2).toList();
        return masks.size() == 1 ? masks.get(0) : mask(field, MaskType.ALL_STAR.name(), null);
    }

    private static FieldAclDecision.MaskRule legacyMask(String field, SysFieldAccessPolicy policy) {
        String code = policy == null ? MaskType.ALL_STAR.name()
                : StrUtil.blankToDefault(policy.getMaskRule(), MaskType.ALL_STAR.name()).trim().toUpperCase(Locale.ROOT);
        String pattern = policy != null && MaskType.CUSTOM.name().equals(code) ? policy.getMaskPattern() : null;
        return mask(field, code, pattern);
    }

    private static FieldAclDecision.MaskRule mask(String field, String code, String pattern) {
        return FieldAclDecision.MaskRule.builder().field(field).maskRule(code).maskPattern(pattern).build();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateRoleAccess(Long tenantId, String objectCode, Long roleId, Map<String, RoleFieldAccess> changes) {
        String code = objectCode.trim();
        Long actor = SessionHelper.getUserId();
        List<SysRoleFieldPermission> existing = rolePermissionMapper.selectByRoleAndObject(tenantId, code, roleId);
        Map<String, SysRoleFieldPermission> byField = existing.stream()
                .collect(Collectors.toMap(SysRoleFieldPermission::getFieldCode, grant -> grant));
        List<SysRoleFieldPermission> inserts = new ArrayList<>();
        changes.forEach((field, access) -> {
            SysRoleFieldPermission grant = byField.get(field);
            if (grant != null) {
                applyAccessToGrant(grant, access, actor);
                rolePermissionMapper.updateRoleAccess(grant);
            } else if (access.level() != FieldAccessLevel.INHERIT) {
                inserts.add(newRoleAccess(tenantId, code, roleId, field, access, actor));
            }
        });
        if (!inserts.isEmpty()) {
            rolePermissionMapper.insertBatch(inserts);
        }
        scheduleRefreshAfterCommit();
    }

    private static SysRoleFieldPermission newRoleAccess(Long tenantId, String code, Long roleId, String field,
                                                       RoleFieldAccess access, Long actor) {
        SysRoleFieldPermission grant = new SysRoleFieldPermission();
        grant.setTenantId(tenantId);
        grant.setObjectCode(code);
        grant.setRoleId(roleId);
        grant.setFieldCode(field);
        grant.setCanView(0);
        grant.setCanEdit(0);
        applyAccessToGrant(grant, access, actor);
        grant.setCreateBy(actor);
        grant.setCreateTime(LocalDateTime.now());
        grant.setUpdateTime(grant.getCreateTime());
        return grant;
    }

    private static void applyAccessToGrant(SysRoleFieldPermission grant, RoleFieldAccess access, Long actor) {
        grant.setAccessLevel(access.level() == FieldAccessLevel.INHERIT ? null : access.level());
        grant.setMaskRule(access.maskRule());
        grant.setMaskPattern(access.maskPattern());
        grant.setUpdateBy(actor);
    }

    @Override
    public List<SysFieldAccessPolicy> listPolicies(Long tenantId, String objectCode) {
        Long tid = tenantId == null ? 1L : tenantId;
        if (StrUtil.isBlank(objectCode)) {
            return List.of();
        }
        return policyMapper.selectByObject(tid, objectCode.trim());
    }

    @Override
    public List<SysRoleFieldPermission> listRolePermissions(Long tenantId, String objectCode) {
        Long tid = tenantId == null ? 1L : tenantId;
        if (StrUtil.isBlank(objectCode)) {
            return List.of();
        }
        return rolePermissionMapper.selectByObject(tid, objectCode.trim());
    }

    @Override
    public List<String> listObjectCodes(Long tenantId) {
        Long tid = tenantId == null ? 1L : tenantId;
        List<String> codes = policyMapper.selectDistinctObjectCodes(tid);
        return codes == null ? List.of() : codes;
    }

    @Override
    public List<Map<String, Object>> listObjectSummaries(Long tenantId) {
        Long tid = tenantId == null ? 1L : tenantId;
        List<SysFieldAccessPolicy> all = policyMapper.selectByTenant(tid);
        if (all == null || all.isEmpty()) {
            return List.of();
        }
        Map<String, List<SysFieldAccessPolicy>> grouped = all.stream()
                .filter(p -> StrUtil.isNotBlank(p.getObjectCode()))
                .collect(Collectors.groupingBy(SysFieldAccessPolicy::getObjectCode, LinkedHashMap::new, Collectors.toList()));
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map.Entry<String, List<SysFieldAccessPolicy>> e : grouped.entrySet()) {
            List<SysFieldAccessPolicy> fields = e.getValue();
            List<String> labels = fields.stream()
                    .map(p -> StrUtil.blankToDefault(p.getFieldLabel(), p.getFieldCode()))
                    .filter(StrUtil::isNotBlank)
                    .collect(Collectors.toList());
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("objectCode", e.getKey());
            row.put("fieldCount", fields.size());
            row.put("fieldLabels", labels);
            result.add(row);
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void replaceObjectConfig(Long tenantId,
                                    String objectCode,
                                    List<SysFieldAccessPolicy> policies,
                                    List<SysRoleFieldPermission> rolePermissions) {
        Long tid = tenantId == null ? SessionHelper.getTenantId() : tenantId;
        if (tid == null) {
            tid = 1L;
        }
        if (StrUtil.isBlank(objectCode)) {
            throw new IllegalArgumentException("objectCode 不能为空");
        }
        String code = objectCode.trim();
        Long userId = SessionHelper.getUserId();
        LocalDateTime now = LocalDateTime.now();

        policyMapper.logicalDeleteByObject(tid, code, userId);
        rolePermissionMapper.logicalDeleteByObject(tid, code, userId);
        insertLegacyPolicies(tid, code, userId, now, safeList(policies));
        insertLegacyGrants(tid, code, userId, now, safeList(rolePermissions));
        scheduleRefreshAfterCommit();
    }

    private void insertLegacyPolicies(Long tid, String code, Long userId, LocalDateTime now,
                                      List<SysFieldAccessPolicy> policies) {
        for (SysFieldAccessPolicy policy : policies) {
            if (policy == null || StrUtil.isBlank(policy.getFieldCode())) {
                continue;
            }
            policy.setId(null);
            policy.setTenantId(tid);
            policy.setObjectCode(code);
            policy.setFieldCode(policy.getFieldCode().trim());
            policy.setMode(normalizeMode(policy.getMode()));
            policy.setUnauthorizedAction(normalizeAction(policy.getUnauthorizedAction()));
            if (ACTION_MASK.equals(policy.getUnauthorizedAction())
                    && StrUtil.isBlank(policy.getMaskRule())) {
                policy.setMaskRule("ALL_STAR");
            }
            policy.setDelFlag(0L);
            policy.setCreateBy(userId);
            policy.setUpdateBy(userId);
            policy.setCreateTime(now);
            policy.setUpdateTime(now);
            policyMapper.insert(policy);
        }
    }

    private void insertLegacyGrants(Long tid, String code, Long userId, LocalDateTime now,
                                    List<SysRoleFieldPermission> rolePermissions) {
        List<SysRoleFieldPermission> grants = new ArrayList<>();
        for (SysRoleFieldPermission grant : rolePermissions) {
            if (grant == null || grant.getRoleId() == null || StrUtil.isBlank(grant.getFieldCode())) {
                continue;
            }
            grant.setId(null);
            grant.setTenantId(tid);
            grant.setObjectCode(code);
            grant.setFieldCode(grant.getFieldCode().trim());
            grant.setCanEdit(Integer.valueOf(1).equals(grant.getCanEdit()) ? 1 : 0);
            grant.setCanView(grant.getCanEdit() == 1 || Integer.valueOf(1).equals(grant.getCanView()) ? 1 : 0);
            grant.setDelFlag(0L);
            grant.setCreateBy(userId);
            grant.setUpdateBy(userId);
            grant.setCreateTime(now);
            grant.setUpdateTime(now);
            grants.add(grant);
        }
        if (!grants.isEmpty()) {
            rolePermissionMapper.insertBatch(grants);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteObjectConfig(Long tenantId, String objectCode) {
        replaceObjectConfig(tenantId, objectCode, List.of(), List.of());
    }

    @Override
    public void refreshCache() {
        reloadLocalCache();
        eventPublisher.publishEvent(new DataScopeCacheRefreshedEvent());
    }

    @Override
    public synchronized void reloadLocalCache() {
        // 启动预热/跨实例刷新时可能尚无租户上下文；全量快照需跨租户加载。
        TenantContextHolder.executeIgnore(() -> {
            List<SysFieldAccessPolicy> policies = safeList(policyMapper.selectAllActive());
            List<SysRoleFieldPermission> grants = safeList(rolePermissionMapper.selectAllActive());

            Map<String, List<SysFieldAccessPolicy>> policyMap = new HashMap<>();
            for (SysFieldAccessPolicy policy : policies) {
                if (policy == null || policy.getTenantId() == null || StrUtil.isBlank(policy.getObjectCode())) {
                    continue;
                }
                policyMap.computeIfAbsent(key(policy.getTenantId(), policy.getObjectCode().trim()),
                        k -> new ArrayList<>()).add(policy);
            }

            Map<String, Map<String, GrantAgg>> grantMap = new HashMap<>();
            for (SysRoleFieldPermission grant : grants) {
                if (grant == null || grant.getTenantId() == null || grant.getRoleId() == null
                        || StrUtil.isBlank(grant.getObjectCode()) || StrUtil.isBlank(grant.getFieldCode())) {
                    continue;
                }
                String objectKey = key(grant.getTenantId(), grant.getObjectCode().trim());
                Map<String, GrantAgg> byField = grantMap.computeIfAbsent(objectKey, k -> new HashMap<>());
                GrantAgg agg = byField.computeIfAbsent(grant.getFieldCode().trim(), k -> new GrantAgg());
                agg.add(grant);
            }

            this.snapshot = new Snapshot(policyMap, grantMap);
            log.info("[FieldPermission] cache reloaded: policies={}, grants={}", policies.size(), grants.size());
            return null;
        });
    }

    private void scheduleRefreshAfterCommit() {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            refreshCache();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                refreshCache();
            }
        });
    }

    private static String normalizeMode(String mode) {
        String value = StrUtil.blankToDefault(mode, MODE_RESTRICTED).trim().toUpperCase(Locale.ROOT);
        return MODE_OPEN.equals(value) ? MODE_OPEN : MODE_RESTRICTED;
    }

    private static String normalizeAction(String action) {
        String value = StrUtil.blankToDefault(action, ACTION_HIDE).trim().toUpperCase(Locale.ROOT);
        return ACTION_MASK.equals(value) ? ACTION_MASK : ACTION_HIDE;
    }

    private static String key(Long tenantId, String objectCode) {
        return tenantId + "::" + objectCode;
    }

    private static <T> List<T> safeList(List<T> list) {
        return list == null ? Collections.emptyList() : list;
    }

    private static final class GrantAgg {
        private final Set<Long> viewRoles = new HashSet<>();
        private final Set<Long> editRoles = new HashSet<>();
        private final Map<Long, RoleFieldAccess> accessByRole = new HashMap<>();
        private boolean legacyRecord;

        private void add(SysRoleFieldPermission grant) {
            Long role = grant.getRoleId();
            if (grant.getAccessLevel() == null) {
                legacyRecord = true;
            } else {
                accessByRole.put(role, new RoleFieldAccess(grant.getAccessLevel(), grant.getMaskRule(), grant.getMaskPattern()));
            }
            if (Integer.valueOf(1).equals(grant.getCanView())) {
                viewRoles.add(role);
            }
            if (Integer.valueOf(1).equals(grant.getCanEdit())) {
                editRoles.add(role);
                viewRoles.add(role);
            }
        }

        private boolean hasLegacyGrants() {
            return legacyRecord || !viewRoles.isEmpty() || !editRoles.isEmpty();
        }
    }

    private record Snapshot(
            Map<String, List<SysFieldAccessPolicy>> policiesByTenantObject,
            Map<String, Map<String, GrantAgg>> grantsByTenantObject
    ) {
        static Snapshot empty() {
            return new Snapshot(Map.of(), Map.of());
        }
    }
}
