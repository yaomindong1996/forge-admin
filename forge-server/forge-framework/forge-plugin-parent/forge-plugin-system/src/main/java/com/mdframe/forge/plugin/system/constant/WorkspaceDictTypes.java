package com.mdframe.forge.plugin.system.constant;

import java.util.Set;

/** 平台管理表单所需的内置字典，可在租户缺项时读取默认租户的选项。 */
public final class WorkspaceDictTypes {

    private static final Set<String> SHARED_TYPES = Set.of(
            "sys_user_type", "sys_user_status", "sys_user_sex", "sys_org_type",
            "sys_normal_disable", "sys_role_type", "sys_role_data_scope");

    private WorkspaceDictTypes() {
    }

    public static boolean hasTemplateOptions(String dictType) {
        return dictType != null && SHARED_TYPES.contains(dictType);
    }
}
