package com.mdframe.forge.starter.auth.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.mdframe.forge.starter.core.context.AuthProperties;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LoginLockServiceImplTest {

    @Test
    void wrongPasswordShouldAccumulateUsernameFailureCount() {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> ops = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(ops);
        when(ops.increment("login:fail:user:alice")).thenReturn(1L, 2L);

        AuthProperties properties = new AuthProperties();
        properties.setMaxLoginAttempts(4);
        properties.setFailRecordExpire(15L);
        properties.setLockDuration(30L);

        LoginLockServiceImpl service = new LoginLockServiceImpl(redisTemplate, properties);

        assertThat(service.recordLoginFailure("Alice", 11L)).isEqualTo(3);
        assertThat(service.recordLoginFailure("alice", 11L)).isEqualTo(2);
        verify(ops, org.mockito.Mockito.times(2)).increment("login:fail:user:alice");
        verify(redisTemplate).expire("login:fail:user:alice", 15L, TimeUnit.MINUTES);
    }

    @Test
    void reachingThresholdShouldLockUsername() {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> ops = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(ops);
        when(ops.increment("login:fail:user:bob")).thenReturn(4L);

        AuthProperties properties = new AuthProperties();
        properties.setMaxLoginAttempts(4);
        properties.setLockDuration(30L);

        LoginLockServiceImpl service = new LoginLockServiceImpl(redisTemplate, properties);
        try (MockedStatic<StpUtil> stp = mockStatic(StpUtil.class)) {
            assertThat(service.recordLoginFailure("bob", 22L)).isEqualTo(0);
            stp.verify(() -> StpUtil.disable(22L, 30L * 60));
        }
        verify(ops).set(eq("login:lock:user:bob"), eq("1"), eq(30L), eq(TimeUnit.MINUTES));
        verify(ops).set(eq("login:fail:22"), anyString(), anyLong(), eq(TimeUnit.MINUTES));
    }

    @Test
    void unknownIdentityLocksUsernameWithoutDisablingAnyUserId() {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> ops = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(ops);
        when(ops.increment("login:fail:user:alice")).thenReturn(4L);

        AuthProperties properties = new AuthProperties();
        properties.setMaxLoginAttempts(4);
        properties.setLockDuration(30L);

        LoginLockServiceImpl service = new LoginLockServiceImpl(redisTemplate, properties);
        try (MockedStatic<StpUtil> stp = mockStatic(StpUtil.class)) {
            assertThat(service.recordLoginFailure("alice", null)).isEqualTo(0);
            stp.verify(() -> StpUtil.disable(org.mockito.ArgumentMatchers.anyLong(), org.mockito.ArgumentMatchers.anyLong()),
                    org.mockito.Mockito.never());
        }
        verify(ops).set(eq("login:lock:user:alice"), eq("1"), eq(30L), eq(TimeUnit.MINUTES));
    }
}
