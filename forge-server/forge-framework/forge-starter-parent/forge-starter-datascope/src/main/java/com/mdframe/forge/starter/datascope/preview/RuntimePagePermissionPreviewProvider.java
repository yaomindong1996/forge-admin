package com.mdframe.forge.starter.datascope.preview;

import com.mdframe.forge.starter.core.session.LoginUser;
import com.mdframe.forge.starter.datascope.model.DataScopeResolution.Source;

import java.util.List;
import java.util.Optional;

/** 由运行时插件解释已挂载页面的权限，系统插件统一检查菜单及接口授权。 */
public interface RuntimePagePermissionPreviewProvider {

    Optional<Preview> resolve(String resourcePath, LoginUser subject);

    record Preview(String pageName, Entry entry, String note, List<Section> sections) {
        public Preview(Section section) {
            this(null, null, null, List.of(section));
        }
    }

    record Entry(String path, String permission, String unavailableReason) {
    }

    record Section(String key, String title, String fieldTargetCode, String renderPath,
                   Scope scope, List<Operation> operations) {
    }

    record Scope(String type, String description, List<Source> sources) {
        public Scope(String type, String description) {
            this(type, description, List.of());
        }
    }

    record Endpoint(String method, String path) {
    }

    record Operation(String key, String label, String method, String path, String unavailableReason,
                     List<String> permissions, String condition, List<Endpoint> prerequisites) {
        public Operation(String key, String label, String method, String path, String unavailableReason) {
            this(key, label, method, path, unavailableReason, List.of(), null, List.of());
        }
    }
}
