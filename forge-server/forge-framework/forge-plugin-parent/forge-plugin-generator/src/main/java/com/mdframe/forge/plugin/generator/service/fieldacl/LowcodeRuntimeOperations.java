package com.mdframe.forge.plugin.generator.service.fieldacl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mdframe.forge.plugin.generator.domain.entity.AiCrudConfig;
import com.mdframe.forge.plugin.generator.dto.AiCrudConfigRenderVO;
import com.mdframe.forge.plugin.generator.dto.AiCrudConfigRenderVO.OperationAccess;
import com.mdframe.forge.plugin.generator.service.AiCrudConfigService;
import com.mdframe.forge.plugin.generator.service.DynamicCrudExcelService;
import com.mdframe.forge.plugin.generator.service.lowcode.runtime.LowcodeRuntimeDataSourceResolver;
import com.mdframe.forge.starter.auth.service.ApiAccessEvaluator;
import com.mdframe.forge.starter.core.session.LoginUser;
import com.mdframe.forge.starter.datascope.preview.RuntimePagePermissionPreviewProvider.Endpoint;
import com.mdframe.forge.starter.datascope.preview.RuntimePagePermissionPreviewProvider.Operation;
import com.mdframe.forge.starter.datascope.service.IFieldPermissionService;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class LowcodeRuntimeOperations {

    static final String CRUD = "/ai/crud/";

    private final ApiAccessEvaluator apiAccess;
    private final AiCrudConfigService configs;
    private final DynamicCrudExcelService excel;
    private final IFieldPermissionService fields;
    private final LowcodeRuntimeDataSourceResolver dataSources;
    private final LowcodeFlowPermissionPreview flows;
    private final ObjectMapper json;

    public void applyAccess(AiCrudConfigRenderVO render, LoginUser subject) {
        String key = render.getConfigKey();
        AiCrudConfig config = configs.getByConfigKey(key);
        AiCrudConfig runtime = config == null ? null : configs.resolvePublishedRuntimeConfig(config);
        boolean writable = runtime != null && writeRestriction(runtime) == null;
        boolean export = allowed(subject, key, Kind.EXPORT) && runtime != null && hasExportableColumns(runtime, subject);
        render.setOperationAccess(new OperationAccess(key, allowed(subject, key, Kind.DETAIL), export,
                writable && allowed(subject, key, Kind.CREATE), writable && allowed(subject, key, Kind.EDIT),
                writable && allowed(subject, key, Kind.DELETE), writable && allowed(subject, key, Kind.BATCH_DELETE),
                writable && allowed(subject, key, Kind.AUDIT_REMOVE), flowAccess(render, subject)));
    }

    private Map<String, Boolean> flowAccess(AiCrudConfigRenderVO render, LoginUser subject) {
        if (subject == null) {
            return Map.of();
        }
        boolean mobile = "h5".equals(subject.getUserClient());
        JsonNode options = json.valueToTree(render.getOptions());
        Map<String, Boolean> result = new LinkedHashMap<>();
        for (Operation operation : flows.describe(render.getObjectCode(), render.getConfigKey(), options,
                mobile, false, false, false, null)) {
            boolean granted = operation.permissions().stream().allMatch(code -> apiAccess.hasPermission(subject, code))
                    && operation.prerequisites().stream().allMatch(api -> apiAccess.canCall(subject, api.path(), api.method()))
                    && apiAccess.canCall(subject, operation.path(), operation.method());
            result.put(operation.key(), granted);
        }
        return result;
    }

    private boolean allowed(LoginUser subject, String key, Kind operation) {
        return apiAccess.canCall(subject, operation.permissionPath(key), operation.method);
    }

    boolean hasExportableColumns(AiCrudConfig runtime, LoginUser subject) {
        var decision = fields.resolve(subject.getTenantId(), runtime.getConfigKey(), subject.getRoleIds());
        return excel.hasExportableColumns(runtime, decision);
    }

    String writeRestriction(AiCrudConfig config) {
        var context = dataSources.resolve(config);
        return context.isReadonly() || !context.isAllowWrite() ? "当前运行数据源未开放写入" : null;
    }

    enum Kind {
        LIST("list", "查看列表", "GET", "/page", null),
        DETAIL("detail", "查看详情", "GET", "/:id", null),
        EXPORT("export", "导出", "POST", "/export", null),
        CREATE("create", "新增", "POST", "", null),
        EDIT("update", "编辑", "PUT", "", "按单据的数据范围、状态和字段权限校验"),
        DELETE("delete", "删除", "DELETE", "/:id", "按单据的数据范围和状态校验"),
        BATCH_DELETE("batchDelete", "批量删除", "DELETE", "/batch", "按所选单据的数据范围和状态校验"),
        AUDIT_REMOVE("auditRemove", "审计删除", "POST", "/remove", "开启删除审计的单据需走此接口");

        private final String key;
        private final String label;
        private final String method;
        private final String suffix;
        private final String condition;

        Kind(String key, String label, String method, String suffix, String condition) {
            this.key = key;
            this.label = label;
            this.method = method;
            this.suffix = suffix;
            this.condition = condition;
        }

        Operation describe(String configKey, JsonNode api, String restriction) {
            return describe(configKey, api, restriction, List.of(), condition);
        }

        Operation describe(String configKey, JsonNode api, String restriction, List<Endpoint> prerequisites,
                           String runtimeCondition) {
            String endpoint = StringUtils.trimToNull(api.path(key).asText());
            if (restriction == null) {
                if (endpoint == null && this == EXPORT) {
                    restriction = "页面未配置标准导出接口";
                } else if (endpoint != null && !matches(endpoint, configKey)) {
                    restriction = "该操作使用自定义接口，暂无法预览";
                }
            }
            return new Operation(key, label, method, permissionPath(configKey), restriction,
                    List.of(), runtimeCondition, prerequisites);
        }

        Endpoint endpoint(String configKey) {
            return new Endpoint(method, permissionPath(configKey));
        }

        private boolean matches(String endpoint, String configKey) {
            int separator = endpoint.indexOf('@');
            String configuredMethod = separator < 0 ? method : endpoint.substring(0, separator);
            String path = StringUtils.substringBefore(endpoint.substring(separator + 1), "?");
            String httpMethod = "postEncrypt".equalsIgnoreCase(configuredMethod) ? "POST" : configuredMethod;
            return method.equalsIgnoreCase(httpMethod) && (CRUD + configKey + suffix)
                    .equals(StringUtils.replace(path, "/{id}", "/:id"));
        }

        private String permissionPath(String configKey) {
            // 冒号是权限匹配器的分隔符，用独立路径段匹配详情通配权限。
            return CRUD + configKey + StringUtils.replace(suffix, "/:id", "/{id}");
        }
    }
}
