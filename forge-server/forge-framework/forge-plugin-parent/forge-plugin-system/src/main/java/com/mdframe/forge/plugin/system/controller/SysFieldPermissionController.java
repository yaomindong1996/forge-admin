package com.mdframe.forge.plugin.system.controller;

import com.mdframe.forge.plugin.system.dto.FieldPermissionSaveDTO;
import com.mdframe.forge.starter.core.annotation.crypto.ApiDecrypt;
import com.mdframe.forge.starter.core.annotation.crypto.ApiEncrypt;
import com.mdframe.forge.starter.core.annotation.log.OperationLog;
import com.mdframe.forge.starter.core.domain.OperationType;
import com.mdframe.forge.starter.core.domain.RespInfo;
import com.mdframe.forge.starter.core.session.SessionHelper;
import com.mdframe.forge.starter.datascope.entity.SysFieldAccessPolicy;
import com.mdframe.forge.starter.datascope.entity.SysRoleFieldPermission;
import com.mdframe.forge.starter.datascope.fieldacl.FieldAclSupport;
import com.mdframe.forge.starter.datascope.model.FieldAclDecision;
import com.mdframe.forge.starter.datascope.service.IFieldPermissionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 通用字段级权限配置台 API。
 */
@RestController
@RequestMapping("/system/fieldPermission")
@RequiredArgsConstructor
@ApiDecrypt
@ApiEncrypt
public class SysFieldPermissionController {

    private final IFieldPermissionService fieldPermissionService;

    @GetMapping("/list")
    @OperationLog(module = "字段权限", type = OperationType.QUERY, desc = "查询字段策略列表")
    public RespInfo<List<SysFieldAccessPolicy>> list(@RequestParam String objectCode) {
        Long tenantId = SessionHelper.getTenantId();
        return RespInfo.success(fieldPermissionService.listPolicies(tenantId, objectCode));
    }

    @GetMapping("/{objectCode}")
    @OperationLog(module = "字段权限", type = OperationType.QUERY, desc = "查询对象字段权限配置")
    public RespInfo<Map<String, Object>> detail(@PathVariable String objectCode) {
        Long tenantId = SessionHelper.getTenantId();
        List<SysFieldAccessPolicy> policies = fieldPermissionService.listPolicies(tenantId, objectCode);
        List<SysRoleFieldPermission> grants = fieldPermissionService.listRolePermissions(tenantId, objectCode);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("objectCode", objectCode);
        payload.put("policies", policies);
        payload.put("roleGrants", grants);
        return RespInfo.success(payload);
    }

    @GetMapping("/effective")
    @OperationLog(module = "字段权限", type = OperationType.QUERY, desc = "查询当前用户生效字段权限")
    public RespInfo<Map<String, Object>> effective(@RequestParam String objectCode) {
        FieldAclDecision decision = fieldPermissionService.resolve(objectCode);
        Map<String, Object> payload = FieldAclSupport.toEffectivePayload(decision);
        payload.put("objectCode", objectCode);
        return RespInfo.success(payload);
    }

    @PostMapping
    @OperationLog(module = "字段权限", type = OperationType.UPDATE, desc = "保存字段权限配置")
    public RespInfo<Void> save(@Valid @RequestBody FieldPermissionSaveDTO dto) {
        Long tenantId = SessionHelper.getTenantId();
        List<SysFieldAccessPolicy> policies = new ArrayList<>();
        Set<String> restrictedFields = new LinkedHashSet<>();
        if (dto.getPolicies() != null) {
            for (FieldPermissionSaveDTO.FieldPolicyItem item : dto.getPolicies()) {
                if (item == null || StringUtils.isBlank(item.getFieldCode())) {
                    continue;
                }
                SysFieldAccessPolicy policy = new SysFieldAccessPolicy();
                policy.setFieldCode(item.getFieldCode().trim());
                policy.setFieldLabel(item.getFieldLabel());
                policy.setMode(item.getMode());
                policy.setUnauthorizedAction(item.getUnauthorizedAction());
                policy.setMaskRule(item.getMaskRule());
                policy.setMaskPattern(item.getMaskPattern());
                policy.setRemark(item.getRemark());
                policies.add(policy);
                if (!"OPEN".equalsIgnoreCase(StringUtils.defaultIfBlank(item.getMode(), "RESTRICTED"))) {
                    restrictedFields.add(policy.getFieldCode());
                }
            }
        }

        List<SysRoleFieldPermission> grants = new ArrayList<>();
        if (dto.getRoleGrants() != null) {
            for (FieldPermissionSaveDTO.RoleGrantItem item : dto.getRoleGrants()) {
                if (item == null || item.getRoleId() == null || StringUtils.isBlank(item.getFieldCode())) {
                    continue;
                }
                String field = item.getFieldCode().trim();
                if (!restrictedFields.isEmpty() && !restrictedFields.contains(field)) {
                    continue;
                }
                SysRoleFieldPermission grant = new SysRoleFieldPermission();
                grant.setRoleId(item.getRoleId());
                grant.setFieldCode(field);
                grant.setCanView(item.getCanView());
                grant.setCanEdit(item.getCanEdit());
                grants.add(grant);
            }
        }

        fieldPermissionService.replaceObjectConfig(tenantId, dto.getObjectCode(), policies, grants);
        return RespInfo.success();
    }

    @PostMapping("/remove")
    @OperationLog(module = "字段权限", type = OperationType.DELETE, desc = "删除对象字段权限配置")
    public RespInfo<Void> remove(@RequestParam String objectCode) {
        Long tenantId = SessionHelper.getTenantId();
        fieldPermissionService.deleteObjectConfig(tenantId, objectCode);
        return RespInfo.success();
    }

    @PostMapping("/refreshCache")
    @OperationLog(module = "字段权限", type = OperationType.UPDATE, desc = "刷新字段权限缓存")
    public RespInfo<Void> refreshCache() {
        SessionHelper.assertAdmin("只有超级管理员可以刷新字段权限缓存");
        fieldPermissionService.refreshCache();
        return RespInfo.success();
    }

    @GetMapping("/objects")
    @OperationLog(module = "字段权限", type = OperationType.QUERY, desc = "列出可选业务对象")
    public RespInfo<List<Map<String, String>>> objects() {
        Long tenantId = SessionHelper.getTenantId();
        List<Map<String, String>> options = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (String code : fieldPermissionService.listObjectCodes(tenantId)) {
            if (StringUtils.isBlank(code) || !seen.add(code.trim())) {
                continue;
            }
            Map<String, String> item = new LinkedHashMap<>();
            item.put("value", code.trim());
            item.put("label", code.trim());
            item.put("source", "policy");
            options.add(item);
        }
        return RespInfo.success(options);
    }

    /**
     * 已配置业务对象摘要列表（列表优先，无需先选对象）。
     */
    @GetMapping("/summaries")
    @OperationLog(module = "字段权限", type = OperationType.QUERY, desc = "已配置对象摘要")
    public RespInfo<List<Map<String, Object>>> summaries() {
        Long tenantId = SessionHelper.getTenantId();
        return RespInfo.success(fieldPermissionService.listObjectSummaries(tenantId));
    }
}
