package com.mdframe.forge.plugin.system.permissionpreview;

import com.mdframe.forge.plugin.system.permissionpreview.RolePermissionPreviewResult.Action;
import com.mdframe.forge.plugin.system.service.ISysResourceService;
import com.mdframe.forge.starter.auth.service.ApiAccessEvaluator;
import com.mdframe.forge.starter.core.session.LoginUser;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

/** 页面操作同时核对客户端按钮、会话权限和受控接口。 */
@Component
@RequiredArgsConstructor
public class PageOperationAccess {

    private final ISysResourceService resources;
    private final ApiAccessEvaluator apiAccess;

    public Action resolve(LoginUser subject, PermissionPreviewBinding.Action action) {
        return resolve(subject, action, true);
    }

    Action resolveSessionOperation(LoginUser subject, PermissionPreviewBinding.Action action) {
        return resolve(subject, action, false);
    }

    private Action resolve(LoginUser subject, PermissionPreviewBinding.Action action, boolean buttonResource) {
        if (subject == null || Boolean.TRUE.equals(subject.getForcePasswordChange())) {
            return new Action(action.key(), action.label(), false, "当前会话不可执行此操作");
        }
        String permission = action.permission();
        if (StringUtils.isNotBlank(permission) && !(buttonResource ? hasButtonPermission(subject, permission)
                : hasSessionPermission(subject, permission))) {
            return new Action(action.key(), action.label(), false, "未授予此操作");
        }
        boolean allowed = StringUtils.isBlank(action.path()) || canCallApi(subject, action.path(), action.method());
        return new Action(action.key(), action.label(), allowed, allowed ? "已授权" : "接口权限未授权",
                allowed ? action.condition() : null);
    }

    boolean hasButtonPermission(LoginUser subject, String permission) {
        return subject.isAdmin() || (resources.selectUserPermissions(subject).contains(permission)
                && hasSessionPermission(subject, permission));
    }

    boolean hasSessionPermission(LoginUser subject, String permission) {
        return apiAccess.hasPermission(subject, permission);
    }

    boolean canCallApi(LoginUser subject, String path, String method) {
        return apiAccess.canCall(subject, path, method);
    }
}
