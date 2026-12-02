package com.mdframe.forge.starter.datascope.service;

import com.mdframe.forge.starter.datascope.entity.SysFieldAccessPolicy;
import com.mdframe.forge.starter.datascope.entity.SysRoleFieldPermission;
import com.mdframe.forge.starter.datascope.model.FieldAclDecision;
import com.mdframe.forge.starter.datascope.model.FieldAccessLevel;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 通用字段级权限：按 objectCode + 当前角色决议 HIDE/MASK/可写。
 */
public interface IFieldPermissionService {

    FieldAclDecision resolve(String objectCode);

    FieldAclDecision resolve(String objectCode, Collection<Long> roleIds);

    FieldAclDecision resolve(Long tenantId, String objectCode, Collection<Long> roleIds);

    List<SysFieldAccessPolicy> listPolicies(Long tenantId, String objectCode);

    List<SysRoleFieldPermission> listRolePermissions(Long tenantId, String objectCode);

    List<String> listObjectCodes(Long tenantId);

    /**
     * 已配置对象摘要：objectCode / fieldCount / fieldLabels。
     */
    List<java.util.Map<String, Object>> listObjectSummaries(Long tenantId);

    void replaceObjectConfig(Long tenantId,
                             String objectCode,
                             List<SysFieldAccessPolicy> policies,
                             List<SysRoleFieldPermission> rolePermissions);

    /** 仅更新当前角色在业务对象上的指定字段。 */
    void updateRoleAccess(Long tenantId, String objectCode, Long roleId, Map<String, FieldAccessLevel> changes);

    /**
     * 删除某业务对象下全部字段策略与角色授权。
     */
    void deleteObjectConfig(Long tenantId, String objectCode);

    void refreshCache();

    void reloadLocalCache();
}
