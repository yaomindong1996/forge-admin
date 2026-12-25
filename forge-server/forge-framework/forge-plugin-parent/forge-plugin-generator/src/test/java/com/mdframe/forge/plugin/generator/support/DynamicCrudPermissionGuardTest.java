package com.mdframe.forge.plugin.generator.support;

import cn.dev33.satoken.stp.StpUtil;
import com.mdframe.forge.starter.core.exception.BusinessException;
import com.mdframe.forge.starter.core.session.LoginUser;
import com.mdframe.forge.starter.core.session.SessionHelper;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mockStatic;

class DynamicCrudPermissionGuardTest {

    private final DynamicCrudPermissionGuard guard = new DynamicCrudPermissionGuard();

    @Test
    void pcUserWithObjectPermissionCanAccess() {
        LoginUser loginUser = user("pc");
        try (MockedStatic<StpUtil> stp = mockStatic(StpUtil.class);
             MockedStatic<SessionHelper> session = mockStatic(SessionHelper.class)) {
            stp.when(StpUtil::isLogin).thenReturn(true);
            session.when(SessionHelper::isAdmin).thenReturn(false);
            session.when(SessionHelper::getLoginUser).thenReturn(loginUser);
            session.when(() -> SessionHelper.hasPermission("ai:crud:orders")).thenReturn(true);

            assertThatCode(() -> guard.assertAccess("orders")).doesNotThrowAnyException();
        }
    }

    @Test
    void h5UserNeedsH5ObjectPermission() {
        LoginUser loginUser = user("h5");
        try (MockedStatic<StpUtil> stp = mockStatic(StpUtil.class);
             MockedStatic<SessionHelper> session = mockStatic(SessionHelper.class)) {
            stp.when(StpUtil::isLogin).thenReturn(true);
            session.when(SessionHelper::isAdmin).thenReturn(false);
            session.when(SessionHelper::getLoginUser).thenReturn(loginUser);
            session.when(() -> SessionHelper.hasPermission("ai:crud:orders")).thenReturn(true);
            session.when(() -> SessionHelper.hasPermission("ai:crud:h5:orders")).thenReturn(false);

            assertThatThrownBy(() -> guard.assertAccess("orders"))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("无权访问该动态业务对象");
        }
    }

    @Test
    void configListPermissionDoesNotGrantAllObjects() {
        LoginUser loginUser = user("pc");
        try (MockedStatic<StpUtil> stp = mockStatic(StpUtil.class);
             MockedStatic<SessionHelper> session = mockStatic(SessionHelper.class)) {
            stp.when(StpUtil::isLogin).thenReturn(true);
            session.when(SessionHelper::isAdmin).thenReturn(false);
            session.when(SessionHelper::getLoginUser).thenReturn(loginUser);
            session.when(() -> SessionHelper.hasPermission("ai:crud:orders")).thenReturn(false);
            session.when(() -> SessionHelper.hasPermission("ai:crud-config:list")).thenReturn(true);

            assertThatThrownBy(() -> guard.assertAccess("orders"))
                    .isInstanceOf(BusinessException.class)
                    .extracting("code")
                    .isEqualTo(403);
        }
    }

    @Test
    void adminCanAccessWithoutObjectPermission() {
        try (MockedStatic<StpUtil> stp = mockStatic(StpUtil.class);
             MockedStatic<SessionHelper> session = mockStatic(SessionHelper.class)) {
            stp.when(StpUtil::isLogin).thenReturn(true);
            session.when(SessionHelper::isAdmin).thenReturn(true);

            assertThatCode(() -> guard.assertAccess("orders")).doesNotThrowAnyException();
        }
    }

    private static LoginUser user(String client) {
        LoginUser loginUser = new LoginUser();
        loginUser.setUserId(21L);
        loginUser.setTenantId(1L);
        loginUser.setUserClient(client);
        return loginUser;
    }
}
