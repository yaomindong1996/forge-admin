package com.mdframe.forge.plugin.system.permissionpreview;

import com.mdframe.forge.plugin.system.entity.SysResource;
import com.mdframe.forge.plugin.system.mapper.RolePermissionPreviewMapper;
import com.mdframe.forge.plugin.system.permissionpreview.RolePermissionPreviewResult.Action;
import com.mdframe.forge.plugin.system.permissionpreview.RolePermissionPreviewResult.PageAccess;
import com.mdframe.forge.starter.core.session.LoginUser;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/** 从菜单下显式登记的按钮和接口读取授权关系。 */
@Component
@RequiredArgsConstructor
public class RegisteredPagePermissionPreview {

    private static final int BUTTON = 3;
    private static final int API = 4;

    private final RolePermissionPreviewMapper mapper;
    private final PageOperationAccess access;

    List<Action> actions(SysResource page, LoginUser subject, PageAccess entry) {
        List<SysResource> registered = mapper.selectPageOperations(page.getTenantId(), page.getId(),
                subject.getUserClient());
        Map<Long, List<SysResource>> children = registered.stream()
                .collect(Collectors.groupingBy(SysResource::getParentId));
        return children.getOrDefault(page.getId(), List.of()).stream()
                .map(resource -> resolve(resource, children.getOrDefault(resource.getId(), List.of()), subject, entry))
                .toList();
    }

    private Action resolve(SysResource resource, List<SysResource> children, LoginUser subject, PageAccess entry) {
        String key = "resource:" + resource.getId();
        String label = resource.getResourceName();
        if (!entry.accessible()) {
            return new Action(key, label, false, entry.reason());
        }
        if (Objects.equals(resource.getResourceType(), API)) {
            boolean allowed = grantedApi(subject, resource);
            return new Action(key, label, allowed, allowed ? "接口已授权" : "接口权限未授权");
        }
        if (!Objects.equals(resource.getResourceType(), BUTTON) || StringUtils.isBlank(resource.getPerms())) {
            return new Action(key, label, false, "按钮尚未登记权限标识");
        }
        Action button = access.resolve(subject, new PermissionPreviewBinding.Action(
                key, label, null, null, resource.getPerms(),
                children.isEmpty() ? "接口和记录规则由业务页面校验" : "实际执行还需满足业务记录的条件"));
        if (button.allowed() && children.stream().anyMatch(api -> !grantedApi(subject, api))) {
            return new Action(key, label, false, "关联接口权限未授权");
        }
        return button;
    }

    private boolean grantedApi(LoginUser subject, SysResource resource) {
        String path = resource.getApiUrl();
        String method = resource.getApiMethod();
        return StringUtils.isNotBlank(path) && access.canCallApi(subject, path, method);
    }
}
