package com.mdframe.forge.plugin.system.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 角色业务模块数据范围展示信息。
 */
@Data
public class RoleModuleDataScopeVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String moduleCode;

    private String moduleName;

    private Integer ruleCount;

    /**
     * 模块覆盖值，为空表示继承默认范围。
     */
    private Integer dataScope;

    private Integer effectiveDataScope;

    /**
     * 与「数据权限配置 → 支持的限制范围」对齐：该业务页 SQL 能否落实对应角色数据范围。
     */
    private boolean supportSelf;

    private boolean supportOrg;

    private boolean supportRegion;

    private boolean supportTenant;

    /**
     * 任一规则开启流程经手可见时为 true。
     */
    private boolean flowRelatedVisible;
}
