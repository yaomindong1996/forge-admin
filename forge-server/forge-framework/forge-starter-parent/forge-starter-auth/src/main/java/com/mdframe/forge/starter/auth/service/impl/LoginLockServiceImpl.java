package com.mdframe.forge.starter.auth.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.mdframe.forge.starter.core.context.AuthProperties;
import com.mdframe.forge.starter.core.session.LoginUser;
import com.mdframe.forge.starter.auth.service.ILoginLockService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * 登录锁定服务实现
 * 使用 Redis 按用户名维度记录登录失败次数
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LoginLockServiceImpl implements ILoginLockService {

    private final StringRedisTemplate stringRedisTemplate;
    private final AuthProperties authProperties;

    private static final String LOGIN_FAIL_KEY_PREFIX = "login:fail:";
    private static final String LOGIN_FAIL_USER_KEY_PREFIX = "login:fail:user:";
    private static final String LOGIN_LOCK_KEY_PREFIX = "login:lock:";
    private static final String LOGIN_LOCK_USER_KEY_PREFIX = "login:lock:user:";

    @Override
    public int recordLoginFailure(LoginUser loginUser) {
        if (loginUser == null) {
            return 0;
        }
        return recordLoginFailure(loginUser.getUsername(), loginUser.getUserId());
    }

    @Override
    public int recordLoginFailure(String username, Long userId) {
        String normalized = normalizeUsername(username);
        if (!StringUtils.hasText(normalized)) {
            return 0;
        }

        int maxAttempts = authProperties.getMaxLoginAttempts();
        long lockDuration = authProperties.getLockDuration();
        String failKey = LOGIN_FAIL_USER_KEY_PREFIX + normalized;

        Long failCount = stringRedisTemplate.opsForValue().increment(failKey);
        if (failCount == null) {
            failCount = 0L;
        }
        if (failCount == 1) {
            stringRedisTemplate.expire(failKey, authProperties.getFailRecordExpire(), TimeUnit.MINUTES);
        }

        log.warn("用户 {} 登录失败 {} 次", normalized, failCount);

        if (failCount >= maxAttempts) {
            stringRedisTemplate.opsForValue().set(
                    LOGIN_LOCK_USER_KEY_PREFIX + normalized, "1", lockDuration, TimeUnit.MINUTES);
            if (userId != null) {
                StpUtil.disable(userId, lockDuration * 60);
                String userFailKey = LOGIN_FAIL_KEY_PREFIX + userId;
                stringRedisTemplate.opsForValue().set(userFailKey, String.valueOf(failCount),
                        authProperties.getFailRecordExpire(), TimeUnit.MINUTES);
            }
            log.warn("用户 {} 因登录失败次数过多被锁定 {} 分钟", normalized, lockDuration);
            return 0;
        }

        return (int) (maxAttempts - failCount);
    }

    @Override
    public boolean isLocked(LoginUser loginUser) {
        if (loginUser == null) {
            return false;
        }
        if (loginUser.getUserId() != null && StpUtil.isDisable(loginUser.getUserId())) {
            return true;
        }
        return isUsernameLocked(loginUser.getUsername());
    }

    @Override
    public boolean isUsernameLocked(String username) {
        String normalized = normalizeUsername(username);
        if (!StringUtils.hasText(normalized)) {
            return false;
        }
        return Boolean.TRUE.equals(stringRedisTemplate.hasKey(LOGIN_LOCK_USER_KEY_PREFIX + normalized));
    }

    @Override
    public long getUsernameLockRemainingTime(String username) {
        String normalized = normalizeUsername(username);
        if (!StringUtils.hasText(normalized)) {
            return 0L;
        }
        Long seconds = stringRedisTemplate.getExpire(LOGIN_LOCK_USER_KEY_PREFIX + normalized, TimeUnit.SECONDS);
        return seconds == null || seconds < 0 ? 0L : seconds;
    }

    @Override
    public void clearLoginFailure(Long userId) {
        if (userId == null) {
            return;
        }
        stringRedisTemplate.delete(LOGIN_FAIL_KEY_PREFIX + userId);
        stringRedisTemplate.delete(LOGIN_LOCK_KEY_PREFIX + userId);
        log.debug("清除用户 {} 的登录失败记录", userId);
    }

    @Override
    public void clearLoginFailure(String username, Long userId) {
        clearLoginFailure(userId);
        String normalized = normalizeUsername(username);
        if (StringUtils.hasText(normalized)) {
            stringRedisTemplate.delete(LOGIN_FAIL_USER_KEY_PREFIX + normalized);
            stringRedisTemplate.delete(LOGIN_LOCK_USER_KEY_PREFIX + normalized);
        }
    }

    @Override
    public long getLockRemainingTime(LoginUser loginUser) {
        if (loginUser == null) {
            return 0L;
        }
        long userLock = loginUser.getUserId() == null ? 0L : StpUtil.getDisableTime(loginUser.getUserId());
        long usernameLock = getUsernameLockRemainingTime(loginUser.getUsername());
        return Math.max(userLock, usernameLock);
    }

    @Override
    public void unlock(Long userId) {
        clearLoginFailure(userId);
        log.info("手动解锁用户: {}", userId);
    }

    private static String normalizeUsername(String username) {
        return username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
    }
}
