package com.mdframe.forge.plugin.system.permissionpreview;

import com.mdframe.forge.starter.datascope.enums.DataScopeType;
import com.mdframe.forge.starter.datascope.model.DataScopeResolution.Kind;
import com.mdframe.forge.starter.datascope.model.FieldAccessLevel;

import java.util.List;

public record RolePermissionPreviewResult(String pageName, String orgName, List<Role> roles,
                                          PageAccess page, List<Action> actions, Scope dataScope, List<Field> fields,
                                          List<Section> sections) {

    public RolePermissionPreviewResult(String pageName, String orgName, List<Role> roles, PageAccess page,
                                       List<Action> actions, Scope dataScope, List<Field> fields) {
        this(pageName, orgName, roles, page, actions, dataScope, fields, List.of());
    }

    public record Subject(Long userId, String userName, String account, Long orgId, String orgName) {
    }

    public record Role(Long id, String name) {
    }

    public record PageAccess(boolean accessible, boolean shownInMenu, String reason) {
    }

    public record Action(String key, String label, boolean allowed, String reason, String condition) {
        public Action(String key, String label, boolean allowed, String reason) {
            this(key, label, allowed, reason, null);
        }
    }

    public record Scope(String type, String description, List<ScopeSource> sources) {
        public Scope(String type, String description) {
            this(type, description, List.of());
        }
    }

    public record ScopeSource(Kind kind, Long roleId, String roleName, DataScopeType roleDefaultScope) {
    }

    public record Section(String key, String title, Scope dataScope, List<Action> actions, List<Field> fields) {
    }

    public record Field(String code, String label, FieldAccessLevel level, List<String> configuredBy) {
    }
}
