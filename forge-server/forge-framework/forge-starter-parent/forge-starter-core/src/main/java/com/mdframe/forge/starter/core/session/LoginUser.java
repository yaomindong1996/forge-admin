package com.mdframe.forge.starter.core.session;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * 登录用户信息
 */
@Data
public class LoginUser implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 租户ID
     */
    private Long tenantId;

    /**
     * 当前租户名称
     */
    private String tenantName;

    /**
     * 当前租户配置的系统名称（取自 sys_tenant.system_name）
     */
    private String systemName;

    /**
     * 可访问租户ID列表
     */
    private List<Long> tenantIds;

    /**
     * 用户名
     */
    private String username;

    /**
     * 真实姓名
     */
    private String realName;

    /**
     * 用户类型（0-系统管理员，1-租户管理员，2-普通用户）
     */
    private Integer userType;

    /**
     * 手机号
     */
    private String phone;

    /**
     * 邮箱
     */
    private String email;

    /**
     * 头像
     */
    private String avatar;

    /**
     * 用户状态（0-禁用，1-正常，2-锁定）
     */
    private Integer userStatus;

    /**
     * 是否必须先修改密码
     */
    private Boolean forcePasswordChange;

    /**
     * 本次会话是否因密码过期而必须改密。
     * 只在用户名密码登录时判定，属于会话态，不落库；改密成功后清除。
     */
    private Boolean passwordExpired;

    /**
     * 角色ID列表
     */
    private List<Long> roleIds;

    /**
     * 角色编码列表
     */
    private Set<String> roleKeys;

    /**
     * 权限标识列表（按钮权限）
     */
    private Set<String> permissions;

    /**
     * API接口权限列表（用于接口权限校验，支持通配符）
     * 示例：["/system/**", "/system/user/add"]
     */
    private List<String> apiPermissions;

    /**
     * 组织ID列表
     */
    private List<Long> orgIds;

    /**
     * 主组织ID
     */
    private Long mainOrgId;

    /**
     * 当前组织ID
     */
    private Long activeOrgId;

    /**
     * 当前组织名称
     */
    private String activeOrgName;

    /**
     * 登录时间
     */
    private Long loginTime;

/**
     * 登录IP
     */
    private String loginIp;

    /**
     * 用户客户端类型（pc, app, h5, wechat）
     */
    private String userClient;
    
    private String deptName;

    /**
     * 行政区划编码
     */
    private String regionCode;

    /**
     * 行政区划名称
     */
    private String regionName;

    /**
     * 行政级别(1-省,2-市,3-区/县,4-乡镇/街道,5-村/社区)
     */
    private Integer regionLevel;

    /**
     * 行政区划全名
     */
    private String regionFullName;

    /**
     * 行政区划祖级编码（如：110000,110100,110101）
     */
    private String regionAncestors;

    /**
     * 注册时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    /**
     * 是否为超级管理员
     */
    public boolean isAdmin() {
        return userType != null && userType == 0;
    }

    /**
     * 是否为租户管理员
     */
    public boolean isTenantAdmin() {
        return userType != null && userType == 1;
    }

    /**
     * 密码过期只存在于登录会话，库内重建不会带出。
     * 切换租户、切换组织或刷新用户信息后要续上，否则强制改密会被清掉。
     */
    public void retainPasswordExpiryFrom(LoginUser previous) {
        if (previous != null && Boolean.TRUE.equals(previous.getPasswordExpired())) {
            setPasswordExpired(true);
            setForcePasswordChange(true);
        }
    }
}
