package com.mdframe.forge.plugin.system.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 角色数据权限一体化保存参数。
 */
@Data
public class RoleDataScopeSettingsDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Integer defaultDataScope;

    /** 为空时保留已保存的组织选择。 */
    @Size(min = 1, message = "请选择至少一个可见组织")
    private List<@NotNull @Positive Long> customOrgIds;

    private List<RoleModuleDataScopeDTO> moduleScopes = new ArrayList<>();
}
