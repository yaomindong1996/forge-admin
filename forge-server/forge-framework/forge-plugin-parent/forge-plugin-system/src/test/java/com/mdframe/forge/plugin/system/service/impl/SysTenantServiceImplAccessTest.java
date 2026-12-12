package com.mdframe.forge.plugin.system.service.impl;

import com.mdframe.forge.plugin.system.dto.SysTenantDTO;
import com.mdframe.forge.plugin.system.entity.SysTenant;
import com.mdframe.forge.plugin.system.mapper.SysTenantMapper;
import com.mdframe.forge.plugin.system.mapper.SysUserMapper;
import com.mdframe.forge.plugin.system.mapper.SysUserOrgMapper;
import com.mdframe.forge.plugin.system.mapper.SysUserOrgRoleMapper;
import com.mdframe.forge.plugin.system.mapper.SysUserPostMapper;
import com.mdframe.forge.plugin.system.mapper.SysUserRoleMapper;
import com.mdframe.forge.plugin.system.mapper.SysUserTenantMapper;
import com.mdframe.forge.plugin.system.service.ISysTenantPackageService;
import com.mdframe.forge.plugin.system.service.ISysUserService;
import com.mdframe.forge.plugin.system.service.IUserLoadService;
import com.mdframe.forge.plugin.system.service.TenantBaseDataBootstrapService;
import com.mdframe.forge.starter.core.session.LoginUser;
import com.mdframe.forge.starter.core.session.SessionHelper;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SysTenantServiceImplAccessTest {

    private static final Long TENANT_ID = 8L;
    private static final Long OTHER_USER_ID = 42L;

    private final SysTenantMapper tenantMapper = mock(SysTenantMapper.class);
    private final SysUserMapper userMapper = mock(SysUserMapper.class);
    private final SysTenantServiceImpl service = new SysTenantServiceImpl(
            tenantMapper,
            userMapper,
            mock(SysUserTenantMapper.class),
            mock(SysUserRoleMapper.class),
            mock(SysUserOrgRoleMapper.class),
            mock(SysUserOrgMapper.class),
            mock(SysUserPostMapper.class),
            mock(IUserLoadService.class),
            mock(ISysUserService.class),
            mock(TenantBaseDataBootstrapService.class),
            mock(ISysTenantPackageService.class));

    @Test
    void normalUserCannotDisableTenant() {
        SysTenantDTO dto = new SysTenantDTO();
        dto.setId(TENANT_ID);
        dto.setTenantName("被篡改");
        dto.setTenantStatus(0);

        try (MockedStatic<SessionHelper> session = mockStatic(SessionHelper.class)) {
            session.when(SessionHelper::getLoginUser).thenReturn(user(2, TENANT_ID));

            assertThatThrownBy(() -> service.updateTenant(dto))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessage("只有租户管理员可以维护当前租户");
        }
        verify(tenantMapper, never()).updateById(any(SysTenant.class));
    }

    @Test
    void normalUserCannotRemoveAnotherMember() {
        try (MockedStatic<SessionHelper> session = mockStatic(SessionHelper.class)) {
            session.when(SessionHelper::getLoginUser).thenReturn(user(2, TENANT_ID));

            assertThatThrownBy(() -> service.removeTenantUser(TENANT_ID, OTHER_USER_ID))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessage("只有租户管理员可以维护当前租户");
        }
        verify(userMapper, never()).deleteById(any());
    }

    @Test
    void tenantAdminOfAnotherTenantCannotUpdate() {
        SysTenantDTO dto = new SysTenantDTO();
        dto.setId(TENANT_ID);
        dto.setTenantName("其它租户");
        dto.setTenantStatus(1);

        try (MockedStatic<SessionHelper> session = mockStatic(SessionHelper.class)) {
            session.when(SessionHelper::getLoginUser).thenReturn(user(1, 9L));

            assertThatThrownBy(() -> service.updateTenant(dto))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessage("只有租户管理员可以维护当前租户");
        }
        verify(tenantMapper, never()).updateById(any(SysTenant.class));
    }

    @Test
    void tenantAdminCanUpdateOwnTenant() {
        when(tenantMapper.updateById(any(SysTenant.class))).thenReturn(1);
        SysTenantDTO dto = new SysTenantDTO();
        dto.setId(TENANT_ID);
        dto.setTenantName("本租户");
        dto.setTenantStatus(1);

        try (MockedStatic<SessionHelper> session = mockStatic(SessionHelper.class)) {
            session.when(SessionHelper::getLoginUser).thenReturn(user(1, TENANT_ID));

            assertThat(service.updateTenant(dto)).isTrue();
        }
        verify(tenantMapper).updateById(any(SysTenant.class));
    }

    @Test
    void tenantAdminPassesMemberGuard() {
        when(userMapper.selectById(OTHER_USER_ID)).thenReturn(null);

        try (MockedStatic<SessionHelper> session = mockStatic(SessionHelper.class)) {
            session.when(SessionHelper::getLoginUser).thenReturn(user(1, TENANT_ID));

            assertThatThrownBy(() -> service.removeTenantUser(TENANT_ID, OTHER_USER_ID))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessage("用户不存在");
        }
        verify(userMapper, never()).deleteById(any());
    }

    private static LoginUser user(int userType, Long tenantId) {
        LoginUser loginUser = new LoginUser();
        loginUser.setUserId(7L);
        loginUser.setUserType(userType);
        loginUser.setTenantId(tenantId);
        return loginUser;
    }
}
