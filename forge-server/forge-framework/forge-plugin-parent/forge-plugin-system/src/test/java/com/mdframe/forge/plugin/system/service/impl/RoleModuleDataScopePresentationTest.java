package com.mdframe.forge.plugin.system.service.impl;

import com.mdframe.forge.plugin.system.vo.RoleModuleDataScopeVO;
import com.mdframe.forge.starter.datascope.entity.SysDataScopeConfig;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RoleModuleDataScopePresentationTest {

    @Test
    void exposesCapabilitiesFromConfigColumns() {
        SysDataScopeConfig selfOnly = new SysDataScopeConfig();
        selfOnly.setResourceCode("CONTRACT_APPROVAL");
        selfOnly.setResourceName("合同审批");
        selfOnly.setUserIdColumn("create_by");
        selfOnly.setOrgIdColumn(" ");
        selfOnly.setRegionCodeColumn(null);
        selfOnly.setTenantIdColumn("");
        selfOnly.setFlowRelatedVisible(0);

        List<RoleModuleDataScopeVO> modules = RoleModuleDataScopePresentation.build(
                List.of(selfOnly), 1, Map.of(), List.of(), Map.of());

        assertEquals(1, modules.size());
        RoleModuleDataScopeVO module = modules.get(0);
        assertEquals("CONTRACT_APPROVAL", module.getModuleCode());
        assertTrue(module.isSupportSelf());
        assertFalse(module.isSupportOrg());
        assertFalse(module.isSupportRegion());
        assertFalse(module.isSupportTenant());
        assertFalse(module.isFlowRelatedVisible());
    }
}
