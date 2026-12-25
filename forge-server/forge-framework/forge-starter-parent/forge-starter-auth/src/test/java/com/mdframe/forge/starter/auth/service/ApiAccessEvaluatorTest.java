package com.mdframe.forge.starter.auth.service;

import com.mdframe.forge.starter.apiconfig.domain.dto.ApiConfigInfo;
import com.mdframe.forge.starter.apiconfig.service.IApiConfigManager;
import com.mdframe.forge.starter.core.context.AuthProperties;
import com.mdframe.forge.starter.core.session.LoginUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ApiAccessEvaluatorTest {

    private IApiConfigManager apiConfigs;
    private IPermissionService permissionService;
    private ApiAccessEvaluator evaluator;

    @BeforeEach
    void setUp() {
        apiConfigs = mock(IApiConfigManager.class);
        permissionService = mock(IPermissionService.class);
        AuthProperties authProperties = new AuthProperties();
        authProperties.setEnableApiPermission(true);
        evaluator = new ApiAccessEvaluator(apiConfigs, authProperties, permissionService);

        ApiConfigInfo apiConfig = new ApiConfigInfo();
        apiConfig.setNeedAuth(true);
        when(apiConfigs.getApiConfig("/data/connection/page", "GET")).thenReturn(apiConfig);
        when(apiConfigs.getApiConfig("/data/connection/123", "GET")).thenReturn(apiConfig);
    }

    @Test
    void queryWildcardGrantDoesNotAuthorizeExactListPath() {
        when(permissionService.isExactApiPermissionConfigured("/data/connection/page", "GET")).thenReturn(true);
        when(permissionService.isExactApiPermissionConfigured("/data/connection/123", "GET")).thenReturn(false);

        LoginUser subject = subject(List.of("GET /data/connection/*"));

        assertThat(evaluator.canCall(subject, "/data/connection/page", "GET")).isFalse();
        assertThat(evaluator.canCall(subject, "/data/connection/123", "GET")).isTrue();
    }

    @Test
    void exactGrantAuthorizesExactPagePath() {
        when(permissionService.isExactApiPermissionConfigured("/data/connection/page", "GET")).thenReturn(true);
        when(permissionService.isExactApiPermissionConfigured("/data/connection/123", "GET")).thenReturn(false);

        LoginUser subject = subject(List.of("GET /data/connection/page"));

        assertThat(evaluator.canCall(subject, "/data/connection/page", "GET")).isTrue();
        assertThat(evaluator.canCall(subject, "/data/connection/123", "GET")).isFalse();
    }

    private static LoginUser subject(List<String> apiPermissions) {
        LoginUser loginUser = new LoginUser();
        loginUser.setUserId(21L);
        loginUser.setApiPermissions(apiPermissions);
        return loginUser;
    }
}
