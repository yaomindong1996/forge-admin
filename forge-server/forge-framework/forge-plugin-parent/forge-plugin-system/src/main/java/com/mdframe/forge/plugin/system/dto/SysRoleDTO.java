package com.mdframe.forge.plugin.system.dto;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 角色新增/修改DTO
 */
@Data
public class SysRoleDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 角色ID（修改时必传）
     */
    private Long id;

    /**
     * 租户编号
     */
    private Long tenantId;

    /**
     * 角色名称（租户内唯一）
     */
    private String roleName;

    /**
     * 角色权限字符串（如：admin,user:view）
     */
    private String roleKey;

    /**
     * 角色类型（1-管理角色，2-业务角色，3-审批角色，4-数据角色）
     */
    private Integer roleType;

    /**
     * 组织适用范围类型（1-租户全局，2-指定组织）
     */
    private Integer orgScopeType;

    /**
     * 权限范围（1-全部数据，2-本租户数据，3-本组织数据，4-本组织及子组织，5-个人数据）
     */
    private Integer dataScope;

    /**
     * 排序（值越小越靠前）
     */
    private Integer sort;

    /**
     * 角色状态（0-禁用，1-正常）
     */
    private Integer roleStatus;

    /**
     * 是否内置保护（0-否，1-是）。仅超级管理员可写入。
     */
    private Integer isSystem;

    /**
     * 备注
     */
    private String remark;

    /**
     * 适用组织ID列表。
     */
    private List<Long> orgIds;
}
