package com.mdframe.forge.plugin.system.service;

import com.mdframe.forge.plugin.system.entity.SysResource;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 把套餐菜单白名单展开成可写入租户管理员角色的资源集合。
 * 白名单只含目录/菜单；授权还必须带上祖先目录（否则侧栏组树丢失）以及其下按钮和 API（否则鉴权 403）。
 */
public final class TenantPackageResourceGrant {

    private static final int BUTTON = 3;
    private static final int API = 4;

    private TenantPackageResourceGrant() {
    }

    public static Set<Long> expand(Collection<Long> whitelist, List<SysResource> resources) {
        if (whitelist == null || whitelist.isEmpty() || resources == null || resources.isEmpty()) {
            return Set.of();
        }
        Map<Long, SysResource> byId = new HashMap<>();
        Map<Long, List<SysResource>> childrenByParent = new HashMap<>();
        for (SysResource resource : resources) {
            if (resource == null || resource.getId() == null) {
                continue;
            }
            byId.put(resource.getId(), resource);
            Long parentId = parentOf(resource);
            childrenByParent.computeIfAbsent(parentId, key -> new ArrayList<>()).add(resource);
        }

        Set<Long> selected = new HashSet<>();
        for (Long id : whitelist) {
            if (id != null && byId.containsKey(id)) {
                selected.add(id);
            }
        }
        if (selected.isEmpty()) {
            return Set.of();
        }

        Set<Long> grant = new HashSet<>(selected);
        for (Long id : selected) {
            addAncestors(byId, grant, id);
            addButtonAndApiDescendants(childrenByParent, grant, id, new HashSet<>());
        }
        return grant;
    }

    private static void addAncestors(Map<Long, SysResource> byId, Set<Long> grant, Long id) {
        Long parentId = parentOf(byId.get(id));
        Set<Long> visited = new HashSet<>();
        while (parentId != 0L && byId.containsKey(parentId) && visited.add(parentId)) {
            grant.add(parentId);
            parentId = parentOf(byId.get(parentId));
        }
    }

    /**
     * 只向下收集按钮和 API。未勾选的子菜单不进入，避免把同级菜单的操作权限一并授出。
     */
    private static void addButtonAndApiDescendants(Map<Long, List<SysResource>> childrenByParent,
                                                   Set<Long> grant,
                                                   Long id,
                                                   Set<Long> visited) {
        if (!visited.add(id)) {
            return;
        }
        for (SysResource child : childrenByParent.getOrDefault(id, List.of())) {
            Integer type = child.getResourceType();
            if (type == null || (type != BUTTON && type != API)) {
                continue;
            }
            if (child.getId() != null) {
                grant.add(child.getId());
                addButtonAndApiDescendants(childrenByParent, grant, child.getId(), visited);
            }
        }
    }

    private static long parentOf(SysResource resource) {
        if (resource == null || resource.getParentId() == null) {
            return 0L;
        }
        return resource.getParentId();
    }
}
