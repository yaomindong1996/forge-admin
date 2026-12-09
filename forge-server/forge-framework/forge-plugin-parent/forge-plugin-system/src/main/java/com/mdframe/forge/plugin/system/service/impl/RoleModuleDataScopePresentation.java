package com.mdframe.forge.plugin.system.service.impl;

import com.mdframe.forge.plugin.system.entity.SysResource;
import com.mdframe.forge.plugin.system.vo.RoleModuleDataScopeVO;
import com.mdframe.forge.starter.datascope.entity.SysDataScopeConfig;
import org.apache.commons.lang3.StringUtils;

import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

final class RoleModuleDataScopePresentation {
    private RoleModuleDataScopePresentation() {
    }

    static List<RoleModuleDataScopeVO> build(List<SysDataScopeConfig> configs, Integer defaultScope,
                                             Map<String, Integer> overrideMap, List<SysResource> resources,
                                             Map<Long, SysResource> resourceMap) {
        Map<String, List<SysDataScopeConfig>> groupedConfigs = configs.stream()
                .filter(config -> StringUtils.isNotBlank(config.getResourceCode()))
                .collect(Collectors.groupingBy(SysDataScopeConfig::getResourceCode,
                        LinkedHashMap::new, Collectors.toList()));

        return groupedConfigs.entrySet().stream()
                .map(entry -> buildModuleDataScope(entry.getKey(), entry.getValue(), defaultScope,
                        overrideMap.get(entry.getKey()), resources, resourceMap))
                .sorted(Comparator.comparing(RoleModuleDataScopeVO::getModuleName,
                        Comparator.nullsLast(String::compareTo)))
                .toList();
    }

    private static RoleModuleDataScopeVO buildModuleDataScope(String moduleCode,
                                                       List<SysDataScopeConfig> configs,
                                                       Integer defaultDataScope,
                                                       Integer overrideDataScope,
                                                       List<SysResource> resources,
                                                       Map<Long, SysResource> resourceMap) {
        RoleModuleDataScopeVO module = new RoleModuleDataScopeVO();
        module.setModuleCode(moduleCode);
        module.setModuleName(resolveModuleName(moduleCode, configs, resources, resourceMap));
        module.setRuleCount(configs.size());
        module.setDataScope(overrideDataScope);
        module.setEffectiveDataScope(overrideDataScope != null ? overrideDataScope : defaultDataScope);
        module.setSupportSelf(configs.stream().anyMatch(config -> StringUtils.isNotBlank(config.getUserIdColumn())));
        module.setSupportOrg(configs.stream().anyMatch(config -> StringUtils.isNotBlank(config.getOrgIdColumn())));
        module.setSupportRegion(configs.stream().anyMatch(config -> StringUtils.isNotBlank(config.getRegionCodeColumn())));
        module.setSupportTenant(configs.stream().anyMatch(config -> StringUtils.isNotBlank(config.getTenantIdColumn())));
        module.setFlowRelatedVisible(configs.stream()
                .anyMatch(config -> Integer.valueOf(1).equals(config.getFlowRelatedVisible())));
        return module;
    }

    private static String resolveModuleName(String moduleCode,
                                     List<SysDataScopeConfig> configs,
                                     List<SysResource> resources,
                                     Map<Long, SysResource> resourceMap) {
        Map<String, Long> menuNameCounts = resources.stream()
                .filter(resource -> resourceMatchesModule(resource, moduleCode))
                .map(resource -> findMenuAncestor(resource, resourceMap))
                .filter(Objects::nonNull)
                .map(SysResource::getResourceName)
                .filter(StringUtils::isNotBlank)
                .collect(Collectors.groupingBy(name -> name, Collectors.counting()));
        if (!menuNameCounts.isEmpty()) {
            return menuNameCounts.entrySet().stream()
                    .max(Map.Entry.<String, Long>comparingByValue()
                            .thenComparing(Map.Entry::getKey))
                    .map(Map.Entry::getKey)
                    .orElse(moduleCode);
        }
        return configs.stream()
                .map(SysDataScopeConfig::getResourceName)
                .filter(StringUtils::isNotBlank)
                .findFirst()
                .orElse(moduleCode);
    }

    private static boolean resourceMatchesModule(SysResource resource, String moduleCode) {
        String permission = resource.getPerms();
        return StringUtils.isNotBlank(permission)
                && (permission.equals(moduleCode) || permission.startsWith(moduleCode + ":"));
    }

    private static SysResource findMenuAncestor(SysResource resource, Map<Long, SysResource> resourceMap) {
        SysResource current = resource;
        Set<Long> visited = new HashSet<>();
        while (current != null && current.getId() != null && visited.add(current.getId())) {
            if (Integer.valueOf(2).equals(current.getResourceType())) {
                return current;
            }
            current = resourceMap.get(current.getParentId());
        }
        return null;
    }
}
