package com.mdframe.forge.plugin.generator.support;

import cn.dev33.satoken.stp.StpUtil;
import com.mdframe.forge.starter.core.exception.BusinessException;
import com.mdframe.forge.starter.core.session.LoginUser;
import com.mdframe.forge.starter.core.session.SessionHelper;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 动态 CRUD 运行时鉴权：按当前客户端和业务对象权限码校验，避免仅依赖登录态。
 */
@Component
public class DynamicCrudPermissionGuard {

    public void assertAccess(String configKey) {
        if (!StpUtil.isLogin()) {
            throw new BusinessException(401, "请先登录");
        }
        if (!StringUtils.hasText(configKey)) {
            throw new BusinessException("业务对象编码不能为空");
        }
        if (SessionHelper.isAdmin() || hasObjectPermission(configKey)) {
            return;
        }
        throw new BusinessException(403, "无权访问该动态业务对象");
    }

    private boolean hasObjectPermission(String configKey) {
        LoginUser loginUser = SessionHelper.getLoginUser();
        String clientCode = loginUser == null ? null : loginUser.getUserClient();
        if ("h5".equalsIgnoreCase(clientCode)) {
            return SessionHelper.hasPermission("ai:crud:h5:" + configKey);
        }
        return SessionHelper.hasPermission("ai:crud:" + configKey);
    }
}
