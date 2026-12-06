package com.mdframe.forge.plugin.system.permissionpreview;

import java.util.List;

/** 声明页面实际使用的查询和操作，供角色工作台解释生效权限。 */
public record PermissionPreviewBinding(String component, String objectCode, String mapperMethod,
                                       List<Action> actions) {

    public record Action(String key, String label, String method, String path, String permission, String condition) {
        public Action(String key, String label, String method, String path, String permission) {
            this(key, label, method, path, permission, null);
        }
    }
}
