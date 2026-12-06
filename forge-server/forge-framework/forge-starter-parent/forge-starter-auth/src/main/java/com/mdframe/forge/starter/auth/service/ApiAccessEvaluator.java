package com.mdframe.forge.starter.auth.service;

import cn.dev33.satoken.strategy.SaStrategy;
import com.mdframe.forge.starter.apiconfig.domain.dto.ApiConfigInfo;
import com.mdframe.forge.starter.apiconfig.service.IApiConfigManager;
import com.mdframe.forge.starter.auth.util.PathMatcher;
import com.mdframe.forge.starter.core.context.AuthProperties;
import com.mdframe.forge.starter.core.session.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;

/** 计算指定会话对普通业务接口的访问权限，供运行配置和角色预览使用。 */
@Component
@RequiredArgsConstructor
public class ApiAccessEvaluator {

    private final IPermissionService permissions;
    private final IApiConfigManager apiConfigs;
    private final AuthProperties authProperties;

    public boolean hasPermission(LoginUser subject, String permission) {
        return subject != null && subject.getPermissions() != null
                && SaStrategy.instance.hasElement.apply(new ArrayList<>(subject.getPermissions()), permission);
    }

    public boolean canCall(LoginUser subject, String path, String method) {
        if (subject == null || Boolean.TRUE.equals(subject.getForcePasswordChange())) {
            return false;
        }
        if (!Boolean.TRUE.equals(authProperties.getEnableApiPermission())) {
            return true;
        }
        ApiConfigInfo config = apiConfigs.getApiConfig(path, method);
        return (config != null && Boolean.FALSE.equals(config.getNeedAuth()))
                || !permissions.isApiPermissionConfigured(path, method)
                || PathMatcher.matchesApiPermission(subject.getApiPermissions(), path, method);
    }
}
