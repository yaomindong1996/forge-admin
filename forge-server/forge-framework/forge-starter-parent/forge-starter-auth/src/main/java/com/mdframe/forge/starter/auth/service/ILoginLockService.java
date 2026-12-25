package com.mdframe.forge.starter.auth.service;

import com.mdframe.forge.starter.core.session.LoginUser;

/**
 * 登录锁定服务接口
 * 用于防止暴力破解密码
 */
public interface ILoginLockService {

    /**
     * 记录登录失败
     *
     * @param loginUser loginUser
     * @return 剩余尝试次数
     */
    int recordLoginFailure(LoginUser loginUser);

    /**
     * 按用户名维度记录登录失败。用户不存在时同样累计，避免通过锁定差异枚举账号。
     *
     * @param username 登录名
     * @param userId   已知用户 ID，未知时传 null
     * @return 剩余尝试次数
     */
    int recordLoginFailure(String username, Long userId);

    /**
     * 检查账号是否被锁定
     *
     * @param loginUser loginUser
     * @return 是否被锁定
     */
    boolean isLocked(LoginUser loginUser);

    /**
     * 按用户名检查是否锁定。
     */
    boolean isUsernameLocked(String username);

    /**
     * 按用户名获取锁定剩余时间（秒）。
     */
    long getUsernameLockRemainingTime(String username);

    /**
     * 清除登录失败记录（登录成功后调用）
     *
     * @param userId 用户id
     */
    void clearLoginFailure(Long userId);

    /**
     * 按用户名清除失败记录。
     */
    void clearLoginFailure(String username, Long userId);

    /**
     * 获取账号锁定剩余时间（秒）
     *
     * @param loginUser 用户名
     * @return 剩余锁定时间（秒），0表示未锁定
     */
    long getLockRemainingTime(LoginUser loginUser);

    /**
     * 手动解锁账号
     *
     * @param userId 用户id
     */
    void unlock(Long userId);
}
