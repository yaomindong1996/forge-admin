package com.mdframe.forge.starter.datascope.service.impl;

import com.mdframe.forge.starter.datascope.entity.SysFieldAccessPolicy;
import com.mdframe.forge.starter.datascope.entity.SysRoleFieldPermission;
import com.mdframe.forge.starter.datascope.mapper.SysFieldAccessPolicyMapper;
import com.mdframe.forge.starter.datascope.mapper.SysRoleFieldPermissionMapper;
import com.mdframe.forge.starter.datascope.model.FieldAclDecision;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FieldPermissionServiceImplTest {

    private SysFieldAccessPolicyMapper policyMapper;
    private SysRoleFieldPermissionMapper grantMapper;
    private FieldPermissionServiceImpl service;

    @BeforeEach
    void setUp() {
        policyMapper = mock(SysFieldAccessPolicyMapper.class);
        grantMapper = mock(SysRoleFieldPermissionMapper.class);
        service = new FieldPermissionServiceImpl(policyMapper, grantMapper, mock(ApplicationEventPublisher.class));
    }

    @Test
    void ceoSeesClearSalaryFinanceHides() {
        SysFieldAccessPolicy salary = policy("hr_employee", "salary", "RESTRICTED", "HIDE", null);
        SysRoleFieldPermission ceoGrant = grant(1001L, "hr_employee", "salary", 1, 1);
        when(policyMapper.selectAllActive()).thenReturn(List.of(salary));
        when(grantMapper.selectAllActive()).thenReturn(List.of(ceoGrant));
        service.reloadLocalCache();

        FieldAclDecision ceo = service.resolve(1L, "hr_employee", List.of(1001L));
        assertTrue(ceo.getClearViewFields().contains("salary"));
        assertTrue(ceo.getWritableFields().contains("salary"));
        assertFalse(ceo.isHidden("salary"));

        FieldAclDecision finance = service.resolve(1L, "hr_employee", List.of(2002L));
        assertTrue(finance.isHidden("salary"));
        assertFalse(finance.canViewClear("salary"));
    }

    @Test
    void unauthorizedMaskKeepsFieldReadonly() {
        SysFieldAccessPolicy phone = policy("employee", "phone", "RESTRICTED", "MASK", "PHONE");
        when(policyMapper.selectAllActive()).thenReturn(List.of(phone));
        when(grantMapper.selectAllActive()).thenReturn(List.of());
        service.reloadLocalCache();

        FieldAclDecision decision = service.resolve(1L, "employee", List.of(9L));
        assertTrue(decision.isMasked("phone"));
        assertEquals("PHONE", decision.getMaskedFields().get("phone").getMaskRule());
        assertTrue(decision.getReadonlyFields().contains("phone"));
        assertFalse(decision.canEdit("phone"));
    }

    private static SysFieldAccessPolicy policy(String objectCode, String field, String mode, String action, String maskRule) {
        SysFieldAccessPolicy policy = new SysFieldAccessPolicy();
        policy.setTenantId(1L);
        policy.setObjectCode(objectCode);
        policy.setFieldCode(field);
        policy.setMode(mode);
        policy.setUnauthorizedAction(action);
        policy.setMaskRule(maskRule);
        policy.setDelFlag(0L);
        return policy;
    }

    private static SysRoleFieldPermission grant(Long roleId, String objectCode, String field, int view, int edit) {
        SysRoleFieldPermission grant = new SysRoleFieldPermission();
        grant.setTenantId(1L);
        grant.setRoleId(roleId);
        grant.setObjectCode(objectCode);
        grant.setFieldCode(field);
        grant.setCanView(view);
        grant.setCanEdit(edit);
        grant.setDelFlag(0L);
        return grant;
    }
}
