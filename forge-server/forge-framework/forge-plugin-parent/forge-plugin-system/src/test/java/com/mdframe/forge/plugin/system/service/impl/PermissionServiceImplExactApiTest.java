package com.mdframe.forge.plugin.system.service.impl;

import com.mdframe.forge.plugin.system.mapper.SysResourceMapper;
import com.mdframe.forge.starter.core.session.LoginUser;
import com.mdframe.forge.starter.core.session.SessionHelper;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

class PermissionServiceImplExactApiTest {

    @Test
    void queryWildcardGrantDoesNotAuthorizeExactListPath() {
        SysResourceMapper mapper = mock(SysResourceMapper.class);
        when(mapper.selectConfiguredApiUrls("GET")).thenReturn(List.of(
                "/data/connection/page",
                "/data/connection/list",
                "/data/connection/*"));
        PermissionServiceImpl service = new PermissionServiceImpl(mapper);

        LoginUser loginUser = new LoginUser();
        loginUser.setUserId(21L);
        loginUser.setApiPermissions(List.of("GET /data/connection/*"));

        try (MockedStatic<SessionHelper> session = mockStatic(SessionHelper.class)) {
            session.when(SessionHelper::getLoginUser).thenReturn(loginUser);

            assertThat(service.hasApiPermission("/data/connection/page", "GET")).isFalse();
            assertThat(service.hasApiPermission("/data/connection/123", "GET")).isTrue();
        }
    }

    @Test
    void listExactGrantAuthorizesPagePath() {
        SysResourceMapper mapper = mock(SysResourceMapper.class);
        when(mapper.selectConfiguredApiUrls("GET")).thenReturn(List.of(
                "/data/connection/page",
                "/data/connection/*"));
        PermissionServiceImpl service = new PermissionServiceImpl(mapper);

        LoginUser loginUser = new LoginUser();
        loginUser.setUserId(21L);
        loginUser.setApiPermissions(List.of("GET /data/connection/page"));

        try (MockedStatic<SessionHelper> session = mockStatic(SessionHelper.class)) {
            session.when(SessionHelper::getLoginUser).thenReturn(loginUser);

            assertThat(service.hasApiPermission("/data/connection/page", "GET")).isTrue();
            assertThat(service.hasApiPermission("/data/connection/123", "GET")).isFalse();
        }
    }
}
