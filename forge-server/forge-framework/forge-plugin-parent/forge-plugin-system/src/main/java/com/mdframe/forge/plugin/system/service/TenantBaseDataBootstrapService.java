package com.mdframe.forge.plugin.system.service;

import com.mdframe.forge.plugin.system.constant.SystemConstants;
import com.mdframe.forge.plugin.system.constant.WorkspaceDictTypes;
import com.mdframe.forge.plugin.system.entity.SysConfig;
import com.mdframe.forge.plugin.system.entity.SysDictData;
import com.mdframe.forge.plugin.system.entity.SysDictType;
import com.mdframe.forge.plugin.system.entity.SysOrg;
import com.mdframe.forge.plugin.system.entity.SysRole;
import com.mdframe.forge.plugin.system.listener.DictChangeEvent;
import com.mdframe.forge.plugin.system.mapper.SysConfigMapper;
import com.mdframe.forge.plugin.system.mapper.SysDictDataMapper;
import com.mdframe.forge.plugin.system.mapper.SysDictTypeMapper;
import com.mdframe.forge.plugin.system.mapper.SysOrgMapper;
import com.mdframe.forge.plugin.system.mapper.SysRoleMapper;
import com.mdframe.forge.plugin.system.mapper.TenantBaseDataBootstrapMapper;
import com.mdframe.forge.starter.core.exception.BusinessException;
import com.mdframe.forge.starter.tenant.context.TenantContextHolder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 新租户基础数据引导：按管理员勾选的数据包从默认租户拷贝或生成骨架数据。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TenantBaseDataBootstrapService {

    public static final Long DEFAULT_TENANT_ID = 1L;
    public static final String TENANT_ADMIN_ROLE_KEY = "tenant_admin";

    private final TenantBaseDataBootstrapMapper bootstrapMapper;
    private final SysDictTypeMapper dictTypeMapper;
    private final SysDictDataMapper dictDataMapper;
    private final SysConfigMapper configMapper;
    private final SysOrgMapper orgMapper;
    private final SysRoleMapper roleMapper;
    private final ApplicationEventPublisher eventPublisher;

    public record BootstrapResult(Map<String, Integer> packageCounts, Set<String> appliedPackages) {
        public static BootstrapResult empty() {
            return new BootstrapResult(Map.of(), Set.of());
        }

        /** 兼容旧字段：字典类型拷贝数。 */
        public int dictTypesCopied() {
            return packageCounts.getOrDefault("dictTypes", 0);
        }

        public int dictDataCopied() {
            return packageCounts.getOrDefault("dictData", 0);
        }

        public int configsCopied() {
            return packageCounts.getOrDefault("configs", 0);
        }

        public boolean dictSkipped() {
            return packageCounts.getOrDefault("dictSkipped", 0) > 0;
        }

        public boolean configSkipped() {
            return packageCounts.getOrDefault("configSkipped", 0) > 0;
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public BootstrapResult ensureFromDefaultTenant(Long targetTenantId) {
        return ensureFromDefaultTenant(targetTenantId, null, null, null);
    }

    /**
     * @param packages   {@code null} 用推荐默认；空集表示不引导
     * @param tenantName 用于生成根组织名称
     */
    @Transactional(rollbackFor = Exception.class)
    public BootstrapResult ensureFromDefaultTenant(Long targetTenantId, List<String> packages, String tenantName) {
        return ensureFromDefaultTenant(targetTenantId, packages, tenantName, null);
    }

    /**
     * @param resourceWhitelist 非空时授予这些菜单、其祖先目录，以及其下按钮/API；空则从默认 admin 角色拷贝并排除租户管理
     */
    @Transactional(rollbackFor = Exception.class)
    public BootstrapResult ensureFromDefaultTenant(Long targetTenantId,
                                                   List<String> packages,
                                                   String tenantName,
                                                   Collection<Long> resourceWhitelist) {
        if (targetTenantId == null) {
            throw new BusinessException("租户ID不能为空");
        }
        if (Objects.equals(targetTenantId, DEFAULT_TENANT_ID)) {
            return BootstrapResult.empty();
        }
        Set<String> selected = TenantBootstrapPackages.normalize(packages);
        if (selected.isEmpty()) {
            return BootstrapResult.empty();
        }
        String orgName = StringUtils.defaultIfBlank(tenantName, "默认组织");
        Set<Long> resources = resourceWhitelist == null ? Set.of() : Set.copyOf(resourceWhitelist);
        return TenantContextHolder.executeIgnore(() -> doBootstrap(targetTenantId, selected, orgName, resources));
    }

    private BootstrapResult doBootstrap(Long targetTenantId, Set<String> selected, String orgName, Set<Long> resourceWhitelist) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        Set<String> applied = new HashSet<>();

        if (selected.contains(TenantBootstrapPackages.DICT_AND_CONFIG)) {
            applied.add(TenantBootstrapPackages.DICT_AND_CONFIG);
            copyDictAndConfig(targetTenantId, counts);
        }
        if (selected.contains(TenantBootstrapPackages.ROOT_ORG)) {
            applied.add(TenantBootstrapPackages.ROOT_ORG);
            counts.put("rootOrg", ensureRootOrg(targetTenantId, orgName));
        }
        if (selected.contains(TenantBootstrapPackages.TENANT_ADMIN_ROLE)) {
            applied.add(TenantBootstrapPackages.TENANT_ADMIN_ROLE);
            counts.put("tenantAdminRole", ensureTenantAdminRole(targetTenantId, resourceWhitelist));
        }
        if (selected.contains(TenantBootstrapPackages.MESSAGE_TEMPLATES)) {
            applied.add(TenantBootstrapPackages.MESSAGE_TEMPLATES);
            int templates = bootstrapMapper.copyMessageTemplates(DEFAULT_TENANT_ID, targetTenantId);
            int bizTypes = bootstrapMapper.copyMessageBizTypes(DEFAULT_TENANT_ID, targetTenantId);
            counts.put("messageTemplates", templates);
            counts.put("messageBizTypes", bizTypes);
        }
        if (selected.contains(TenantBootstrapPackages.FLOW_ASSIST)) {
            applied.add(TenantBootstrapPackages.FLOW_ASSIST);
            int phrases = bootstrapMapper.copyFlowCommentPhrases(DEFAULT_TENANT_ID, targetTenantId);
            int spel = bootstrapMapper.copyFlowSpelTemplates(DEFAULT_TENANT_ID, targetTenantId);
            counts.put("flowCommentPhrases", phrases);
            counts.put("flowSpelTemplates", spel);
        }
        if (selected.contains(TenantBootstrapPackages.DATA_SCOPE_PRESETS)) {
            applied.add(TenantBootstrapPackages.DATA_SCOPE_PRESETS);
            counts.put("dataScopePresets", bootstrapMapper.copyDataScopeConfigs(DEFAULT_TENANT_ID, targetTenantId));
        }

        log.info("租户 {} 基础数据引导完成: packages={}, counts={}", targetTenantId, applied, counts);
        return new BootstrapResult(counts, applied);
    }

    private void copyDictAndConfig(Long targetTenantId, Map<String, Integer> counts) {
        copyDictionaries(targetTenantId, counts);

        boolean configSkipped = bootstrapMapper.countActiveConfigs(targetTenantId) > 0;
        int configsCopied = 0;
        if (!configSkipped) {
            for (SysConfig source : bootstrapMapper.selectActiveConfigs(DEFAULT_TENANT_ID)) {
                if (configMapper.insert(copyConfig(source, targetTenantId)) > 0) {
                    configsCopied++;
                }
            }
        }
        counts.put("configSkipped", configSkipped ? 1 : 0);
        counts.put("configs", configsCopied);
    }

    private void copyDictionaries(Long targetTenantId, Map<String, Integer> counts) {
        Set<String> existingTypes = new HashSet<>();
        bootstrapMapper.selectActiveDictTypes(targetTenantId)
                .forEach(type -> existingTypes.add(type.getDictType()));
        Set<String> typesWithOptions = new HashSet<>();
        bootstrapMapper.selectActiveDictData(targetTenantId)
                .forEach(option -> typesWithOptions.add(option.getDictType()));
        Set<String> changedDictTypes = new HashSet<>();
        Set<String> typesToPopulate = new HashSet<>();
        int typesCopied = 0;
        // 已有少量业务字典时不能整包跳过：继续补齐默认租户缺失的类型与选项（含工作区字典）。
        for (SysDictType source : bootstrapMapper.selectActiveDictTypes(DEFAULT_TENANT_ID)) {
            String code = source.getDictType();
            if (!existingTypes.contains(code)) {
                if (dictTypeMapper.insert(copyDictType(source, targetTenantId)) > 0) {
                    typesCopied++;
                    existingTypes.add(code);
                    changedDictTypes.add(code);
                    if (!typesWithOptions.contains(code)) {
                        typesToPopulate.add(code);
                    }
                }
            } else if (!typesWithOptions.contains(code)) {
                // 类型在、选项空：一律补选项（不限于 WorkspaceDictTypes，避免半引导租户长期缺字典）
                typesToPopulate.add(code);
            }
        }
        int dataCopied = copyDictionaryOptions(targetTenantId, typesToPopulate, changedDictTypes);
        counts.put("dictTypes", typesCopied);
        counts.put("dictData", dataCopied);
        counts.put("dictSkipped", typesCopied == 0 && dataCopied == 0 && !existingTypes.isEmpty() ? 1 : 0);
        // 无论是否写入，都通知目标租户清字典缓存，避免引导前空结果残留。
        eventPublisher.publishEvent(new DictChangeEvent(
                this,
                changedDictTypes.isEmpty() ? Set.of("sys_role_data_scope") : changedDictTypes,
                targetTenantId));
    }

    private int copyDictionaryOptions(Long targetTenantId, Set<String> typesToPopulate, Set<String> changedDictTypes) {
        if (typesToPopulate.isEmpty()) {
            return 0;
        }
        List<SysDictData> sourceOptions = bootstrapMapper.selectActiveDictData(DEFAULT_TENANT_ID).stream()
                .filter(source -> typesToPopulate.contains(source.getDictType()))
                .toList();
        Map<Long, Long> copiedCodes = new HashMap<>();
        for (SysDictData source : sourceOptions) {
            SysDictData copy = copyDictData(source, targetTenantId);
            if (dictDataMapper.insert(copy) > 0) {
                copiedCodes.put(source.getDictCode(), copy.getDictCode());
                changedDictTypes.add(copy.getDictType());
            }
        }
        for (SysDictData source : sourceOptions) {
            Long newCode = copiedCodes.get(source.getDictCode());
            Long newParent = copiedCodes.get(source.getParentDictCode());
            if (newCode != null && newParent != null) {
                SysDictData patch = new SysDictData();
                patch.setDictCode(newCode);
                patch.setParentDictCode(newParent);
                dictDataMapper.updateById(patch);
            }
        }
        return copiedCodes.size();
    }

    private int ensureRootOrg(Long targetTenantId, String orgName) {
        if (bootstrapMapper.countActiveOrgs(targetTenantId) > 0) {
            return 0;
        }
        SysOrg org = new SysOrg();
        org.setTenantId(targetTenantId);
        org.setOrgName(orgName);
        org.setParentId(0L);
        org.setAncestors("0");
        org.setSort(0);
        org.setOrgType("1");
        org.setOrgStatus(1);
        org.setDelFlag(0L);
        org.setRemark("租户创建时自动生成");
        return orgMapper.insert(org) > 0 ? 1 : 0;
    }

    private int ensureTenantAdminRole(Long targetTenantId, Set<Long> resourceWhitelist) {
        if (bootstrapMapper.countRolesByKey(targetTenantId, TENANT_ADMIN_ROLE_KEY) > 0) {
            return 0;
        }
        SysRole role = new SysRole();
        role.setTenantId(targetTenantId);
        role.setRoleName("租户管理员");
        role.setRoleKey(TENANT_ADMIN_ROLE_KEY);
        role.setRoleType(1);
        role.setOrgScopeType(1);
        role.setDataScope(SystemConstants.RoleDataScope.TENANT);
        role.setSort(1);
        role.setRoleStatus(1);
        role.setIsSystem(1);
        role.setRemark("租户创建时自动生成（不含租户管理菜单）");
        role.setDelFlag(0L);
        if (roleMapper.insert(role) <= 0 || role.getId() == null) {
            return 0;
        }
        int resources;
        if (resourceWhitelist != null && !resourceWhitelist.isEmpty()) {
            // 套餐树只提交目录/菜单。不补祖先时侧栏按 parentId 组树会丢掉页面；
            // 不补按钮和 API 时租户管理员能看见菜单，但操作和接口鉴权全部 403。
            Set<Long> grantIds = TenantPackageResourceGrant.expand(
                    resourceWhitelist, bootstrapMapper.selectActiveResourceLinks());
            if (grantIds.isEmpty()) {
                log.warn("租户 {} 套餐菜单白名单没有可授予的资源", targetTenantId);
                return 1;
            }
            resources = bootstrapMapper.copyRoleResourcesByWhitelist(
                    targetTenantId, role.getId(), grantIds);
        } else {
            Long sourceRoleId = bootstrapMapper.selectTemplateAdminRoleId(DEFAULT_TENANT_ID);
            if (sourceRoleId == null) {
                log.warn("默认租户无 admin 角色，跳过租户 {} 的管理员菜单拷贝", targetTenantId);
                return 1;
            }
            resources = bootstrapMapper.copyRoleResourcesExcludingTenantMgmt(
                    DEFAULT_TENANT_ID, sourceRoleId, targetTenantId, role.getId());
        }
        return 1 + Math.max(resources, 0);
    }

    private static SysDictType copyDictType(SysDictType source, Long targetTenantId) {
        SysDictType copy = new SysDictType();
        copy.setTenantId(targetTenantId);
        copy.setDictName(source.getDictName());
        copy.setDictType(source.getDictType());
        copy.setDictStatus(source.getDictStatus());
        copy.setRemark(source.getRemark());
        copy.setDelFlag(0L);
        return copy;
    }

    private static SysDictData copyDictData(SysDictData source, Long targetTenantId) {
        SysDictData copy = new SysDictData();
        copy.setTenantId(targetTenantId);
        copy.setDictSort(source.getDictSort());
        copy.setDictLabel(source.getDictLabel());
        copy.setDictValue(source.getDictValue());
        copy.setDictType(source.getDictType());
        copy.setCssClass(source.getCssClass());
        copy.setListClass(source.getListClass());
        copy.setIsDefault(source.getIsDefault());
        copy.setParentDictCode(null);
        copy.setLinkedDictType(source.getLinkedDictType());
        copy.setLinkedDictValue(source.getLinkedDictValue());
        copy.setDictStatus(source.getDictStatus());
        copy.setRemark(source.getRemark());
        copy.setDelFlag(0L);
        return copy;
    }

    private static SysConfig copyConfig(SysConfig source, Long targetTenantId) {
        SysConfig copy = new SysConfig();
        copy.setTenantId(targetTenantId);
        copy.setConfigName(source.getConfigName());
        copy.setConfigKey(source.getConfigKey());
        copy.setConfigValue(source.getConfigValue());
        copy.setConfigType(source.getConfigType());
        copy.setConfigDesc(source.getConfigDesc());
        copy.setSort(source.getSort());
        copy.setDelFlag(0L);
        return copy;
    }
}
