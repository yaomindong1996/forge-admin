package com.mdframe.forge.plugin.system.service.impl;

import com.mdframe.forge.plugin.system.entity.SysOrg;
import com.mdframe.forge.plugin.system.entity.SysTenant;
import com.mdframe.forge.plugin.system.entity.SysUser;
import com.mdframe.forge.plugin.system.mapper.SysOrgMapper;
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
import com.mdframe.forge.starter.tenant.context.TenantContextHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 密码过期只记在登录会话。切换租户或组织会按库重建 LoginUser，
 * 这两个接口又豁免强制改密拦截，重建时丢掉标记后过期账号可以继续使用系统。
 */
class SessionPasswordExpirySwitchTest {

    @AfterEach
    void clearTenant() {
        TenantContextHolder.clear();
    }

    @Test
    void switchTenantKeepsPasswordExpiryFromTheCurrentSession() {
        SysTenantMapper tenantMapper = mock(SysTenantMapper.class);
        SysUserMapper userMapper = mock(SysUserMapper.class);
        SysUserTenantMapper userTenantMapper = mock(SysUserTenantMapper.class);
        IUserLoadService userLoadService = mock(IUserLoadService.class);
        SysTenantServiceImpl service = new SysTenantServiceImpl(
                tenantMapper, userMapper, userTenantMapper,
                mock(SysUserRoleMapper.class), mock(SysUserOrgRoleMapper.class),
                mock(SysUserOrgMapper.class), mock(SysUserPostMapper.class),
                userLoadService, mock(ISysUserService.class),
                mock(TenantBaseDataBootstrapService.class), mock(ISysTenantPackageService.class));

        LoginUser current = sessionUser();
        SysTenant tenant = new SysTenant();
        tenant.setId(23L);
        tenant.setTenantStatus(1);
        when(tenantMapper.selectById(23L)).thenReturn(tenant);
        when(userTenantMapper.selectCount(any())).thenReturn(1L);
        when(userMapper.selectById(7L)).thenReturn(new SysUser());
        LoginUser fresh = reloadedUser();
        when(userLoadService.loadUserByUserId(7L, 23L)).thenReturn(fresh);

        try (MockedStatic<SessionHelper> session = mockStatic(SessionHelper.class)) {
            session.when(SessionHelper::getLoginUser).thenReturn(current);

            LoginUser switched = service.switchTenant(23L);

            assertThat(switched).isSameAs(fresh);
            assertThat(fresh.getPasswordExpired()).isTrue();
            assertThat(fresh.getForcePasswordChange()).isTrue();
            assertThat(fresh.getUserClient()).isEqualTo("pc");
            session.verify(() -> SessionHelper.setLoginUser(fresh));
        }
    }

    @Test
    void switchTenantDoesNotInventExpiryWhenTheSessionIsNotExpired() {
        SysTenantMapper tenantMapper = mock(SysTenantMapper.class);
        SysUserMapper userMapper = mock(SysUserMapper.class);
        SysUserTenantMapper userTenantMapper = mock(SysUserTenantMapper.class);
        IUserLoadService userLoadService = mock(IUserLoadService.class);
        SysTenantServiceImpl service = new SysTenantServiceImpl(
                tenantMapper, userMapper, userTenantMapper,
                mock(SysUserRoleMapper.class), mock(SysUserOrgRoleMapper.class),
                mock(SysUserOrgMapper.class), mock(SysUserPostMapper.class),
                userLoadService, mock(ISysUserService.class),
                mock(TenantBaseDataBootstrapService.class), mock(ISysTenantPackageService.class));

        LoginUser current = sessionUser();
        current.setPasswordExpired(false);
        current.setForcePasswordChange(false);
        SysTenant tenant = new SysTenant();
        tenant.setId(23L);
        tenant.setTenantStatus(1);
        when(tenantMapper.selectById(23L)).thenReturn(tenant);
        when(userTenantMapper.selectCount(any())).thenReturn(1L);
        when(userMapper.selectById(7L)).thenReturn(new SysUser());
        LoginUser fresh = reloadedUser();
        when(userLoadService.loadUserByUserId(7L, 23L)).thenReturn(fresh);

        try (MockedStatic<SessionHelper> session = mockStatic(SessionHelper.class)) {
            session.when(SessionHelper::getLoginUser).thenReturn(current);

            service.switchTenant(23L);

            assertThat(fresh.getPasswordExpired()).isNull();
            assertThat(fresh.getForcePasswordChange()).isFalse();
            verify(userLoadService).loadUserByUserId(7L, 23L);
        }
    }

    @Test
    void switchOrgKeepsPasswordExpiryFromTheCurrentSession() {
        SysOrgMapper orgMapper = mock(SysOrgMapper.class);
        SysUserOrgMapper userOrgMapper = mock(SysUserOrgMapper.class);
        IUserLoadService userLoadService = mock(IUserLoadService.class);
        SysOrgServiceImpl service = new SysOrgServiceImpl(
                orgMapper, mock(SysTenantMapper.class), userOrgMapper, userLoadService);

        LoginUser current = sessionUser();
        current.setActiveOrgId(11L);
        SysOrg org = new SysOrg();
        org.setId(12L);
        org.setTenantId(23L);
        when(orgMapper.selectById(12L)).thenReturn(org);
        when(userOrgMapper.selectOrgIdsByUserTenant(23L, 7L)).thenReturn(List.of(12L));
        LoginUser fresh = reloadedUser();
        when(userLoadService.loadUserByUserId(7L, 23L, 12L)).thenReturn(fresh);

        try (MockedStatic<SessionHelper> session = mockStatic(SessionHelper.class)) {
            session.when(SessionHelper::getLoginUser).thenReturn(current);

            LoginUser switched = service.switchCurrentOrg(12L);

            assertThat(switched).isSameAs(fresh);
            assertThat(fresh.getPasswordExpired()).isTrue();
            assertThat(fresh.getForcePasswordChange()).isTrue();
            session.verify(() -> SessionHelper.setLoginUser(fresh));
        }
    }

    private static LoginUser sessionUser() {
        LoginUser current = new LoginUser();
        current.setUserId(7L);
        current.setTenantId(23L);
        current.setUserType(2);
        current.setLoginTime(1000L);
        current.setLoginIp("127.0.0.1");
        current.setUserClient("pc");
        current.setPasswordExpired(true);
        current.setForcePasswordChange(true);
        return current;
    }

    private static LoginUser reloadedUser() {
        LoginUser fresh = new LoginUser();
        fresh.setUserId(7L);
        fresh.setTenantId(23L);
        fresh.setUserType(2);
        fresh.setForcePasswordChange(false);
        return fresh;
    }
}
