package com.mdframe.forge.starter.auth.service;

import java.util.List;

/**
 * 权限服务接口
 */
public interface IPermissionService {

    /**
     * 获取当前用户的API权限列表（用于接口权限校验）
     * 返回API资源的apiUrl列表，支持通配符
     *
     * @return API权限列表，如：["/system/user/**", "/system/role/list"]
     */
    List<String> getCurrentUserApiPermissions();

    /**
     * 检查指定API是否已配置为受控接口。
     *
     * @param apiUrl API地址，如：/system/user/add
     * @param method HTTP方法，如：GET/POST
     * @return 是否已配置API权限资源
     */
    boolean isApiPermissionConfigured(String apiUrl, String method);

    /** 请求路径是否与已登记 API 资源完全一致，用于精确授权优先于兄弟通配。 */
    boolean isExactApiPermissionConfigured(String apiUrl, String method);

    /**
     * 检查当前用户是否有访问指定API的权限
     *
     * @param apiUrl API地址，如：/system/user/add
     * @return 是否有权限
     */
    boolean hasApiPermission(String apiUrl);

    /** 按 HTTP 方法检查当前用户是否拥有该 API 授权。 */
    boolean hasApiPermission(String apiUrl, String method);
}
