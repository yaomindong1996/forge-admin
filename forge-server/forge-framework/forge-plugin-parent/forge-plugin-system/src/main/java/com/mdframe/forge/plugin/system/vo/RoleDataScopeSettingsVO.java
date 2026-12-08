package com.mdframe.forge.plugin.system.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 角色数据权限设置。
 */
@Data
public class RoleDataScopeSettingsVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Integer defaultDataScope;

    private List<Long> customOrgIds = new ArrayList<>();

    private boolean legacyCustomOrgs;

    private List<Organization> organizations = new ArrayList<>();

    private List<RoleModuleDataScopeVO> modules = new ArrayList<>();

    @Data
    public static class Organization implements Serializable {
        private static final long serialVersionUID = 1L;

        private Long id;
        private Long parentId;
        private String name;
    }
}
