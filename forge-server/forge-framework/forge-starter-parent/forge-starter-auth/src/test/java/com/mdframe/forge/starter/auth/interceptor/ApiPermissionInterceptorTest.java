package com.mdframe.forge.starter.auth.interceptor;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaIgnore;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.stp.StpUtil;
import com.mdframe.forge.starter.apiconfig.domain.dto.ApiConfigInfo;
import com.mdframe.forge.starter.apiconfig.service.IApiConfigManager;
import com.mdframe.forge.starter.auth.service.IPermissionService;
import com.mdframe.forge.starter.core.annotation.api.ApiPermissionIgnore;
import com.mdframe.forge.starter.core.context.AuthProperties;
import com.mdframe.forge.starter.core.session.LoginUser;
import com.mdframe.forge.starter.core.session.SessionHelper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.method.HandlerMethod;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ApiPermissionInterceptorTest {

    private IPermissionService permissionService;
    private AuthProperties authProperties;
    private IApiConfigManager apiConfigManager;
    private ApiPermissionInterceptor interceptor;

    @BeforeEach
    void setUp() {
        permissionService = mock(IPermissionService.class);
        authProperties = new AuthProperties();
        authProperties.setEnableApiPermission(true);
        apiConfigManager = mock(IApiConfigManager.class);
        interceptor = new ApiPermissionInterceptor(permissionService, authProperties, apiConfigManager);
        ApiConfigInfo apiConfig = new ApiConfigInfo();
        apiConfig.setNeedAuth(true);
        when(apiConfigManager.getApiConfig(anyString(), anyString())).thenReturn(apiConfig);
    }

    @Test
    void configuredApiStillChecksApiPermissionWhenSaAnnotationPresent() throws Exception {
        when(permissionService.isApiPermissionConfigured("/data/connection/page", "GET")).thenReturn(true);
        when(permissionService.hasApiPermission("/data/connection/page", "GET")).thenReturn(false);

        try (MockedStatic<StpUtil> stp = mockStatic(StpUtil.class)) {
            stp.when(StpUtil::isLogin).thenReturn(false);
            assertThatThrownBy(() -> interceptor.preHandle(
                    request("GET", "/data/connection/page"), new MockHttpServletResponse(),
                    handler("configuredWithSa")))
                    .isInstanceOf(NotPermissionException.class)
                    .hasMessageContaining("无权限访问该接口");
        }
        verify(permissionService).hasApiPermission("/data/connection/page", "GET");
    }

    @Test
    void configuredApiAllowsAuthorizedUserEvenWithSaAnnotation() throws Exception {
        when(permissionService.isApiPermissionConfigured("/data/connection/page", "GET")).thenReturn(true);
        when(permissionService.hasApiPermission("/data/connection/page", "GET")).thenReturn(true);

        try (MockedStatic<StpUtil> stp = mockStatic(StpUtil.class)) {
            stp.when(StpUtil::isLogin).thenReturn(false);
            assertThat(interceptor.preHandle(
                    request("GET", "/data/connection/page"), new MockHttpServletResponse(),
                    handler("configuredWithSa"))).isTrue();
        }
    }

    @Test
    void unconfiguredApiKeepsExplicitSaActionCheck() throws Exception {
        when(permissionService.isApiPermissionConfigured("/custom/action", "POST")).thenReturn(false);

        try (MockedStatic<StpUtil> stp = mockStatic(StpUtil.class)) {
            stp.when(StpUtil::isLogin).thenReturn(false);
            assertThat(interceptor.preHandle(
                    request("POST", "/custom/action"), new MockHttpServletResponse(),
                    handler("configuredWithSa"))).isTrue();
        }
        verify(permissionService, never()).hasApiPermission("/custom/action", "POST");
    }

    @Test
    void unconfiguredApiWithoutSaAnnotationIsDenied() throws Exception {
        when(permissionService.isApiPermissionConfigured("/custom/open", "GET")).thenReturn(false);
        when(permissionService.hasApiPermission("/custom/open", "GET")).thenReturn(false);

        try (MockedStatic<StpUtil> stp = mockStatic(StpUtil.class)) {
            stp.when(StpUtil::isLogin).thenReturn(false);
            assertThatThrownBy(() -> interceptor.preHandle(
                    request("GET", "/custom/open"), new MockHttpServletResponse(),
                    handler("unconfiguredWithoutSa")))
                    .isInstanceOf(NotPermissionException.class)
                    .hasMessageContaining("接口未配置API权限资源");
        }
    }

    @Test
    void apiPermissionIgnoreDoesNotBypassForcePasswordChangeForSsoTicket() throws Exception {
        LoginUser loginUser = forceChangeUser();
        try (MockedStatic<StpUtil> stp = mockStatic(StpUtil.class);
             MockedStatic<SessionHelper> session = mockStatic(SessionHelper.class)) {
            stp.when(StpUtil::isLogin).thenReturn(true);
            session.when(SessionHelper::getLoginUser).thenReturn(loginUser);

            assertThatThrownBy(() -> interceptor.preHandle(
                    request("POST", "/auth/sso/ticket"), new MockHttpServletResponse(),
                    handler("ssoTicket")))
                    .isInstanceOf(NotPermissionException.class)
                    .hasMessageContaining("必须先修改");
        }
    }

    @Test
    void apiPermissionIgnoreDoesNotBypassForcePasswordChangeForRefresh() throws Exception {
        LoginUser loginUser = forceChangeUser();
        try (MockedStatic<StpUtil> stp = mockStatic(StpUtil.class);
             MockedStatic<SessionHelper> session = mockStatic(SessionHelper.class)) {
            stp.when(StpUtil::isLogin).thenReturn(true);
            session.when(SessionHelper::getLoginUser).thenReturn(loginUser);

            assertThatThrownBy(() -> interceptor.preHandle(
                    request("POST", "/auth/refreshToken"), new MockHttpServletResponse(),
                    handler("refreshToken")))
                    .isInstanceOf(NotPermissionException.class)
                    .hasMessageContaining("必须先修改");
        }
    }

    @Test
    void forcePasswordChangeStillAllowsChangePasswordAndUserInfo() throws Exception {
        LoginUser loginUser = forceChangeUser();
        try (MockedStatic<StpUtil> stp = mockStatic(StpUtil.class);
             MockedStatic<SessionHelper> session = mockStatic(SessionHelper.class)) {
            stp.when(StpUtil::isLogin).thenReturn(true);
            session.when(SessionHelper::getLoginUser).thenReturn(loginUser);

            assertThat(interceptor.preHandle(
                    request("POST", "/auth/changePassword"), new MockHttpServletResponse(),
                    handler("changePassword"))).isTrue();
            assertThat(interceptor.preHandle(
                    request("GET", "/auth/userInfo"), new MockHttpServletResponse(),
                    handler("userInfo"))).isTrue();
        }
    }

    @Test
    void anonymousLoginRemainsAvailableDuringPasswordFlows() throws Exception {
        try (MockedStatic<StpUtil> stp = mockStatic(StpUtil.class)) {
            stp.when(StpUtil::isLogin).thenReturn(false);
            assertThat(interceptor.preHandle(
                    request("POST", "/auth/login"), new MockHttpServletResponse(),
                    handler("login"))).isTrue();
        }
    }

    private static LoginUser forceChangeUser() {
        LoginUser loginUser = new LoginUser();
        loginUser.setUserId(11L);
        loginUser.setTenantId(1L);
        loginUser.setForcePasswordChange(true);
        return loginUser;
    }

    private static MockHttpServletRequest request(String method, String uri) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, uri);
        request.setRequestURI(uri);
        return request;
    }

    private static HandlerMethod handler(String methodName) throws Exception {
        return new HandlerMethod(new SampleController(), SampleController.class.getMethod(methodName));
    }

    public static class SampleController {
        @SaCheckPermission("data:connection:list")
        public void configuredWithSa() {
        }

        public void unconfiguredWithoutSa() {
        }

        @ApiPermissionIgnore
        public void ssoTicket() {
        }

        @ApiPermissionIgnore
        public void refreshToken() {
        }

        @ApiPermissionIgnore
        public void changePassword() {
        }

        @ApiPermissionIgnore
        public void userInfo() {
        }

        @SaIgnore
        public void login() {
        }
    }
}
