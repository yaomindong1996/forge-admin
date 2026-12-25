package com.mdframe.forge.plugin.system.strategy;

import com.mdframe.forge.plugin.system.auth.LoginPasswordDecoder;
import com.mdframe.forge.plugin.system.auth.LoginPasswordEncryptionPolicy;
import com.mdframe.forge.plugin.system.constant.SystemConstants;
import com.mdframe.forge.plugin.system.entity.SysUser;
import com.mdframe.forge.plugin.system.mapper.SysUserMapper;
import com.mdframe.forge.plugin.system.mapper.SysUserTenantMapper;
import com.mdframe.forge.plugin.system.service.impl.UserLoadServiceImpl;
import com.mdframe.forge.plugin.system.vo.SysUserTenantVO;
import com.mdframe.forge.starter.auth.constant.AuthResultCodes;
import com.mdframe.forge.starter.auth.domain.LoginRequest;
import com.mdframe.forge.starter.auth.service.ILoginLockService;
import com.mdframe.forge.starter.core.context.AuthProperties;
import com.mdframe.forge.starter.core.exception.BusinessException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PasswordLoginLockCountingTest {

    @Test
    void wrongPasswordFromUserLoadIncrementsUsernameCountWithoutDisablingAnyUser() {
        SysUserMapper userMapper = mock(SysUserMapper.class);
        UserLoadServiceImpl userLoadService = spy(userLoadService(userMapper, mock(SysUserTenantMapper.class)));
        SysUser first = user(11L, "alice", "encoded-a");
        SysUser second = user(22L, "alice", "encoded-b");
        when(userMapper.selectUsersByUsernameForLogin("alice")).thenReturn(List.of(first, second));
        doReturn(false).when(userLoadService).matchPassword("bad-password", "encoded-a");
        doReturn(false).when(userLoadService).matchPassword("bad-password", "encoded-b");

        ILoginLockService loginLockService = mock(ILoginLockService.class);
        when(loginLockService.recordLoginFailure(eq("alice"), isNull())).thenReturn(3);
        UsernamePasswordAuthStrategy strategy = strategy(userLoadService, loginLockService);

        assertThatThrownBy(() -> strategy.authenticate(loginRequest("alice", "bad-password", null)))
                .isInstanceOf(BusinessException.class)
                .satisfies(error -> {
                    BusinessException exception = (BusinessException) error;
                    org.assertj.core.api.Assertions.assertThat(exception.getCode())
                            .isEqualTo(AuthResultCodes.INVALID_CREDENTIALS);
                });

        verify(userMapper).selectUsersByUsernameForLogin("alice");
        verify(loginLockService).recordLoginFailure("alice", null);
        verify(loginLockService, never()).recordLoginFailure(anyString(), anyLong());
    }

    @Test
    void tenantSelectionAfterMatchedPasswordDoesNotCountAsLoginFailure() {
        SysUserMapper userMapper = mock(SysUserMapper.class);
        SysUserTenantMapper userTenantMapper = mock(SysUserTenantMapper.class);
        UserLoadServiceImpl userLoadService = spy(userLoadService(userMapper, userTenantMapper));
        SysUser user = user(10L, "alice", "encoded");
        when(userMapper.selectUsersByUsernameForLogin("alice")).thenReturn(List.of(user));
        doReturn(true).when(userLoadService).matchPassword("Secret123", "encoded");
        when(userTenantMapper.selectUserTenants(10L, true)).thenReturn(List.of(
                membership(1L, "默认租户"),
                membership(2L, "分公司")));

        ILoginLockService loginLockService = mock(ILoginLockService.class);
        UsernamePasswordAuthStrategy strategy = strategy(userLoadService, loginLockService);

        assertThatThrownBy(() -> strategy.authenticate(loginRequest("alice", "Secret123", null)))
                .isInstanceOf(BusinessException.class)
                .satisfies(error -> {
                    BusinessException exception = (BusinessException) error;
                    org.assertj.core.api.Assertions.assertThat(exception.getCode())
                            .isEqualTo(AuthResultCodes.TENANT_SELECTION_REQUIRED);
                });

        verify(loginLockService, never()).recordLoginFailure(anyString(), anyLong());
        verify(loginLockService, never()).recordLoginFailure(anyString(), isNull());
    }

    private static UsernamePasswordAuthStrategy strategy(UserLoadServiceImpl userLoadService,
                                                         ILoginLockService loginLockService) {
        LoginPasswordEncryptionPolicy encryptionPolicy = mock(LoginPasswordEncryptionPolicy.class);
        when(encryptionPolicy.isEnabled()).thenReturn(false);
        @SuppressWarnings("unchecked")
        LoginPasswordDecoder decoder = new LoginPasswordDecoder(encryptionPolicy, mock(ObjectProvider.class));

        AuthProperties authProperties = new AuthProperties();
        authProperties.setEnableLoginLock(true);
        authProperties.setLockDuration(30L);

        UsernamePasswordAuthStrategy strategy = new UsernamePasswordAuthStrategy();
        ReflectionTestUtils.setField(strategy, "loginPasswordDecoder", decoder);
        ReflectionTestUtils.setField(strategy, "userLoadService", userLoadService);
        ReflectionTestUtils.setField(strategy, "loginLockService", loginLockService);
        ReflectionTestUtils.setField(strategy, "authProperties", authProperties);
        return strategy;
    }

    private static UserLoadServiceImpl userLoadService(SysUserMapper userMapper, SysUserTenantMapper userTenantMapper) {
        return new UserLoadServiceImpl(
                userMapper, null, null, null, null, userTenantMapper, null, null, null,
                null, null, null, null);
    }

    private static SysUser user(Long id, String username, String password) {
        SysUser user = new SysUser();
        user.setId(id);
        user.setUsername(username);
        user.setPassword(password);
        user.setUserType(SystemConstants.UserType.NORMAL_USER);
        return user;
    }

    private static SysUserTenantVO membership(Long tenantId, String tenantName) {
        SysUserTenantVO vo = new SysUserTenantVO();
        vo.setTenantId(tenantId);
        vo.setTenantName(tenantName);
        return vo;
    }

    private static LoginRequest loginRequest(String username, String password, Long tenantId) {
        LoginRequest request = new LoginRequest();
        request.setUsername(username);
        request.setPassword(password);
        request.setTenantId(tenantId);
        return request;
    }
}
