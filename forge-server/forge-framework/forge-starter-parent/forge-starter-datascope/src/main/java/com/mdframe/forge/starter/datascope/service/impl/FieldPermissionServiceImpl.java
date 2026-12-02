package com.mdframe.forge.starter.datascope.service.impl;

import com.mdframe.forge.starter.core.session.SessionHelper;
import com.mdframe.forge.starter.tenant.context.TenantContextHolder;
import com.mdframe.forge.starter.datascope.entity.SysFieldAccessPolicy;
import com.mdframe.forge.starter.datascope.entity.SysRoleFieldPermission;
import com.mdframe.forge.starter.datascope.event.DataScopeCacheRefreshedEvent;
import com.mdframe.forge.starter.datascope.mapper.SysFieldAccessPolicyMapper;
import com.mdframe.forge.starter.datascope.mapper.SysRoleFieldPermissionMapper;
import com.mdframe.forge.starter.datascope.model.FieldAclDecision;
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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
        if (policies.isEmpty()) {
            return FieldAclDecision.empty();
        }

        Set<Long> roles = roleIds == null ? Set.of() : new HashSet<>(roleIds);
        Map<String, GrantAgg> grants = snap.grantsByTenantObject
                .getOrDefault(key(effectiveTenant, code), Map.of());
        if (grants.isEmpty() && effectiveTenant != 1L) {
            grants = snap.grantsByTenantObject.getOrDefault(key(1L, code), Map.of());
        }

        Set<String> hidden = new LinkedHashSet<>();
        Map<String, FieldAclDecision.MaskRule> masked = new LinkedHashMap<>();
        Set<String> readonly = new LinkedHashSet<>();
        Set<String> writable = new LinkedHashSet<>();
        Set<String> clearView = new LinkedHashSet<>();

        for (SysFieldAccessPolicy policy : policies) {
            if (policy == null || StrUtil.isBlank(policy.getFieldCode())) {
                continue;
            }
            String field = policy.getFieldCode().trim();
            String mode = StrUtil.blankToDefault(policy.getMode(), MODE_RESTRICTED)
                    .trim().toUpperCase(Locale.ROOT);
            if (MODE_OPEN.equals(mode)) {
                writable.add(field);
                clearView.add(field);
                continue;
            }

            GrantAgg grant = grants.get(field);
            boolean canView = false;
            boolean canEdit = false;
            if (grant != null) {
                for (Long roleId : roles) {
                    if (grant.viewRoles.contains(roleId)) {
                        canView = true;
                    }
                    if (grant.editRoles.contains(roleId)) {
                        canEdit = true;
                    }
                }
            }
            if (canEdit) {
                canView = true;
            }

            if (canView) {
                clearView.add(field);
                if (canEdit) {
                    writable.add(field);
                } else {
                    readonly.add(field);
                }
                continue;
            }

            String action = StrUtil.blankToDefault(policy.getUnauthorizedAction(), ACTION_HIDE)
                    .trim().toUpperCase(Locale.ROOT);
            if (ACTION_MASK.equals(action)) {
                masked.put(field, FieldAclDecision.MaskRule.builder()
                        .field(field)
                        .maskRule(StrUtil.blankToDefault(policy.getMaskRule(), "ALL_STAR"))
                        .maskPattern(policy.getMaskPattern())
                        .build());
                readonly.add(field);
            } else {
                hidden.add(field);
            }
        }

        return FieldAclDecision.builder()
                .hiddenFields(hidden)
                .maskedFields(masked)
                .readonlyFields(readonly)
                .writableFields(writable)
                .clearViewFields(clearView)
                .build();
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

        List<SysFieldAccessPolicy> policyList = policies == null ? List.of() : policies;
        for (SysFieldAccessPolicy policy : policyList) {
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

        List<SysRoleFieldPermission> grants = new ArrayList<>();
        if (rolePermissions != null) {
            for (SysRoleFieldPermission grant : rolePermissions) {
                if (grant == null || grant.getRoleId() == null || StrUtil.isBlank(grant.getFieldCode())) {
                    continue;
                }
                grant.setId(null);
                grant.setTenantId(tid);
                grant.setObjectCode(code);
                grant.setFieldCode(grant.getFieldCode().trim());
                grant.setCanView(grant.getCanView() != null && grant.getCanView() == 1 ? 1 : 0);
                grant.setCanEdit(grant.getCanEdit() != null && grant.getCanEdit() == 1 ? 1 : 0);
                if (grant.getCanEdit() == 1) {
                    grant.setCanView(1);
                }
                grant.setDelFlag(0L);
                grant.setCreateBy(userId);
                grant.setUpdateBy(userId);
                grant.setCreateTime(now);
                grant.setUpdateTime(now);
                grants.add(grant);
            }
        }
        if (!grants.isEmpty()) {
            rolePermissionMapper.insertBatch(grants);
        }

        scheduleRefreshAfterCommit();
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
    public void reloadLocalCache() {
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
                if (grant.getCanView() != null && grant.getCanView() == 1) {
                    agg.viewRoles.add(grant.getRoleId());
                }
                if (grant.getCanEdit() != null && grant.getCanEdit() == 1) {
                    agg.editRoles.add(grant.getRoleId());
                    agg.viewRoles.add(grant.getRoleId());
                }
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
