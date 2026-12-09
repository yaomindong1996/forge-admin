package com.mdframe.forge.plugin.generator.service.fieldacl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.mdframe.forge.plugin.generator.constant.BusinessApplicationPublishStatus;
import com.mdframe.forge.plugin.generator.domain.entity.AiCrudConfig;
import com.mdframe.forge.plugin.generator.service.AiCrudConfigService;
import com.mdframe.forge.plugin.generator.service.DynamicDataScopeService;
import com.mdframe.forge.plugin.generator.service.businessapp.BusinessApplicationRuntimeConfigOverlayService;
import com.mdframe.forge.starter.core.enums.EnableStatus;
import com.mdframe.forge.starter.core.session.LoginUser;
import com.mdframe.forge.starter.datascope.enums.DataScopeType;
import com.mdframe.forge.starter.datascope.model.DataScopeResolution;
import com.mdframe.forge.starter.datascope.preview.RuntimePagePermissionPreviewProvider;
import com.mdframe.forge.starter.datascope.preview.RuntimePagePermissionPreviewProvider.Endpoint;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponents;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.List;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

import static com.mdframe.forge.plugin.generator.service.fieldacl.LowcodeRuntimeOperations.CRUD;
import static com.mdframe.forge.plugin.generator.service.fieldacl.LowcodeRuntimeOperations.Kind.AUDIT_REMOVE;
import static com.mdframe.forge.plugin.generator.service.fieldacl.LowcodeRuntimeOperations.Kind.BATCH_DELETE;
import static com.mdframe.forge.plugin.generator.service.fieldacl.LowcodeRuntimeOperations.Kind.CREATE;
import static com.mdframe.forge.plugin.generator.service.fieldacl.LowcodeRuntimeOperations.Kind.DELETE;
import static com.mdframe.forge.plugin.generator.service.fieldacl.LowcodeRuntimeOperations.Kind.DETAIL;
import static com.mdframe.forge.plugin.generator.service.fieldacl.LowcodeRuntimeOperations.Kind.EXPORT;
import static com.mdframe.forge.plugin.generator.service.fieldacl.LowcodeRuntimeOperations.Kind.EDIT;
import static com.mdframe.forge.plugin.generator.service.fieldacl.LowcodeRuntimeOperations.Kind.LIST;

@Component
@RequiredArgsConstructor
public class LowcodePermissionPreviewProvider implements RuntimePagePermissionPreviewProvider {

    private static final Pattern DESKTOP_PATH = Pattern.compile("^/?ai/crud-page/([\\w-]+)/?$");
    private static final Pattern MOBILE_PATH = Pattern.compile("^/?pages/(?:lowcode-runtime|app-entry)/?$");
    private static final Pattern CONFIG_KEY = Pattern.compile("^[\\w-]+$");
    private static final String RENDER = "/ai/crud-config/render/";

    private final AiCrudConfigService configs;
    private final DynamicDataScopeService dataScopes;
    private final LowcodeRuntimeOperations runtimeOperations;
    private final BusinessApplicationRuntimeConfigOverlayService applicationOverlay;
    private final LowcodeFlowPermissionPreview flows;
    private final ObjectMapper json;

    @Override
    public Optional<Preview> resolve(String resourcePath, LoginUser subject) {
        Mount mount = resolveMount(resourcePath, subject.getUserClient());
        if (mount == null) {
            return Optional.empty();
        }
        Section section = describe(mount, subject, mount.configKey(), null, json.missingNode());
        Entry entry = section.renderPath() == null ? null : new Entry(section.renderPath(), null, null);
        return Optional.of(new Preview(null, entry, null, List.of(section)));
    }

    Section describePortalBlock(String key, String title, String configKey, JsonNode props, LoginUser subject,
                                Long applicationId) {
        return describe(new Mount(configKey, false, PageMode.LIST, null, applicationId, false, null),
                subject, key, title, props);
    }

    private Section describe(Mount mount, LoginUser subject, String key, String title, JsonNode blockProps) {
        AiCrudConfig config = configs.getByConfigKey(mount.configKey());
        if (config == null || !Objects.equals(config.getTenantId(), subject.getTenantId())
                || EnableStatus.ENABLED.matches(config.getStatus()) || !"CONFIG".equals(config.getMode())) {
            return unavailable(key, title, "该业务页面不可用，请核对挂载配置及启用状态");
        }
        if ("LOWCODE".equals(config.getBuildMode())
                && !BusinessApplicationPublishStatus.PUBLISHED.getCode().equals(config.getPublishStatus())) {
            return unavailable(key, title, "业务对象尚未发布，发布后可预览生效权限");
        }
        AiCrudConfig runtime = configs.resolvePublishedRuntimeConfig(config);
        var render = configs.buildRenderConfig(runtime);
        applicationOverlay.overlayForPermissionPreview(mount.configKey(), mount.appId(), mount.applicationId(),
                render, subject);
        ObjectNode options = jsonObject(render.getOptions());
        ObjectNode api = jsonObject(render.getApiConfig());
        applyBlockOverrides(options, api, blockProps, mount.configKey());
        Scope scope = previewScope(runtime, subject);
        List<Operation> operations = new ArrayList<>(previewOperations(mount, runtime, options, api, subject));
        boolean formOnly = formOnly(mount, options);
        operations.addAll(flows.describe(render.getObjectCode(), mount.configKey(), options, mount.mobile(), formOnly,
                mount.mode() == PageMode.CUSTOM, mount.createAndSubmit(), mount.createProcess()));
        return new Section(key, title, mount.configKey(), RENDER + mount.configKey(), scope, List.copyOf(operations));
    }

    private ObjectNode jsonObject(Object value) {
        JsonNode node = json.valueToTree(value);
        return node instanceof ObjectNode object ? object : json.createObjectNode();
    }

    private void applyBlockOverrides(ObjectNode options, ObjectNode api, JsonNode props, String configKey) {
        for (String key : List.of("formOnly", "showExport", "hideToolbar", "hideAdd", "hideBatchDelete", "loadDetailOnEdit")) {
            if (props.path(key).isBoolean()) {
                options.set(key, props.get(key));
            }
        }
        if (props.path("builtinRowActions").isArray() && !props.path("builtinRowActions").isEmpty()) {
            options.set("builtinRowActions", props.get("builtinRowActions"));
        }
        for (String key : List.of("list", "detail", "export", "create", "update", "delete")) {
            String endpoint = StringUtils.firstNonBlank(
                    props.path(key + "Api").asText(), api.path(key).asText());
            if (endpoint != null) {
                api.put(key, endpoint.replace(CRUD + "当前配置", CRUD + configKey));
            }
        }
    }

    private List<Operation> previewOperations(Mount mount, AiCrudConfig runtime, JsonNode options, JsonNode api,
                                              LoginUser subject) {
        PageMode mode = formOnly(mount, options) ? PageMode.CREATE : mount.mode();
        String entryReason = mode.nonListReason;
        String writeRestriction = runtimeOperations.writeRestriction(runtime);
        if (mount.mobile()) {
            api = json.createObjectNode();
        }
        String detailsReason = mode == PageMode.DETAIL || mode == PageMode.EDIT ? null
                : StringUtils.firstNonBlank(entryReason,
                        mount.mobile() ? null : rowRestriction(options, "detail", "查看详情"));
        String createReason = createRestriction(mode, mount.mobile(), options);
        String editReason = editRestriction(mode, mount.mobile(), options);
        String removeReason = mount.mobile() ? "移动端页面未提供内置删除入口"
                : StringUtils.firstNonBlank(entryReason, rowRestriction(options, "delete", "删除"));
        String batchReason = mount.mobile() ? removeReason : batchDeleteRestriction(entryReason, options);
        List<Endpoint> editPrerequisites = mount.mobile() || options.path("loadDetailOnEdit").asBoolean(true)
                ? List.of(DETAIL.endpoint(mount.configKey())) : List.of();
        String editCondition = mount.mobile() && mode == PageMode.LIST
                ? "从草稿详情进入，按单据数据范围和字段权限校验" : "按单据数据范围、状态和字段权限校验";
        return List.of(
                LIST.describe(mount.configKey(), api, entryReason),
                DETAIL.describe(mount.configKey(), api, detailsReason),
                EXPORT.describe(mount.configKey(), api,
                        exportRestriction(mount, runtime, options, subject, entryReason)),
                CREATE.describe(mount.configKey(), api, StringUtils.firstNonBlank(createReason, writeRestriction)),
                EDIT.describe(mount.configKey(), api, StringUtils.firstNonBlank(editReason, writeRestriction),
                        editPrerequisites, editCondition),
                DELETE.describe(mount.configKey(), api, StringUtils.firstNonBlank(removeReason, writeRestriction)),
                BATCH_DELETE.describe(mount.configKey(), api, StringUtils.firstNonBlank(batchReason, writeRestriction)),
                AUDIT_REMOVE.describe(mount.configKey(), api,
                        StringUtils.firstNonBlank(removeReason, writeRestriction,
                                options.path("dataAuditObjectId").asText().isBlank() ? "页面未配置删除审计" : null)));
    }

    private String createRestriction(PageMode mode, boolean mobile, JsonNode options) {
        if (mode == PageMode.LIST && !mobile
                && (options.path("hideAdd").asBoolean() || options.path("hideToolbar").asBoolean())) {
            return "页面未开启新增入口";
        }
        return mode == PageMode.CREATE ? null : mode.nonListReason;
    }

    private String editRestriction(PageMode mode, boolean mobile, JsonNode options) {
        String entryReason = mode == PageMode.DETAIL || mode == PageMode.EDIT ? null : mode.nonListReason;
        return entryReason == null && !mobile ? rowRestriction(options, "edit", "编辑") : entryReason;
    }

    private String batchDeleteRestriction(String entryReason, JsonNode options) {
        return StringUtils.firstNonBlank(entryReason,
                options.path("hideBatchDelete").asBoolean() || options.path("hideToolbar").asBoolean()
                        ? "页面未开启批量删除入口" : null);
    }

    private boolean formOnly(Mount mount, JsonNode options) {
        return mount.mode() == PageMode.CREATE
                || (!mount.mobile() && mount.mode() == PageMode.LIST && options.path("formOnly").asBoolean());
    }

    private String exportRestriction(Mount mount, AiCrudConfig runtime, JsonNode options, LoginUser subject,
                                     String entryReason) {
        if (entryReason != null) {
            return entryReason;
        }
        if (mount.mobile()) {
            return "移动端页面未提供导出入口";
        }
        if (!options.path("showExport").asBoolean(false) || options.path("hideToolbar").asBoolean(false)) {
            return "页面未开启导出入口";
        }
        return runtimeOperations.hasExportableColumns(runtime, subject) ? null : "当前角色没有可导出的字段";
    }

    private String rowRestriction(JsonNode options, String key, String label) {
        for (JsonNode action : options.path("builtinRowActions")) {
            if (key.equalsIgnoreCase(action.path("key").asText())
                    && action.path("visible").isBoolean() && !action.path("visible").asBoolean()) {
                return "页面未开启" + label + "操作";
            }
        }
        return null;
    }

    private Scope previewScope(AiCrudConfig runtime, LoginUser subject) {
        DynamicDataScopeService.ReadScope effective = dataScopes.previewReadScope(runtime, subject);
        if (effective.type() == null) {
            return new Scope("PAGE_POLICY", "按页面的租户策略查询，未叠加角色数据范围",
                    List.of(new DataScopeResolution.Source(DataScopeResolution.Kind.PAGE_POLICY)));
        }
        String organization = StringUtils.defaultIfBlank(subject.getActiveOrgName(), "当前组织");
        String text = effective.description();
        if (text == null) {
            text = scopeDescription(effective.type(), organization);
            if (effective.includesRelatedRecords()) {
                text += "，同时包含有权查看的流程经手记录";
            }
        }
        return new Scope(effective.type().name(), text, effective.sources());
    }

    private String scopeDescription(DataScopeType type, String organization) {
        return switch (type) {
            case ALL, TENANT_ALL -> "当前租户可访问的记录";
            case SELF -> "仅查看本人记录";
            case ORG -> "仅查看" + organization + "的记录";
            case ORG_AND_CHILD -> "查看" + organization + "及下级组织的记录";
            case CUSTOM -> "仅查看角色指定组织的记录";
            case REGION -> "按成员行政区划查询";
            case COMBINED -> type.getDescription();
        };
    }

    private Section unavailable(String key, String title, String reason) {
        return new Section(key, title, null, null, new Scope("UNAVAILABLE", reason), List.of());
    }

    private Mount resolveMount(String path, String client) {
        if (StringUtils.isBlank(path)) {
            return null;
        }
        UriComponents route;
        try {
            route = UriComponentsBuilder.fromUriString(path).build();
        } catch (IllegalArgumentException e) {
            return null;
        }
        if (route.getScheme() != null || route.getHost() != null || route.getPath() == null) {
            return null;
        }
        var desktop = DESKTOP_PATH.matcher(route.getPath());
        if ("pc".equals(client) && desktop.matches()) {
            return desktopMount(route, desktop.group(1));
        }
        String key = StringUtils.firstNonBlank(route.getQueryParams().getFirst("configKey"),
                route.getQueryParams().getFirst("runtimeConfigKey"), route.getQueryParams().getFirst("pageConfigKey"));
        if ("h5".equals(client) && MOBILE_PATH.matcher(route.getPath()).matches()
                && key != null && CONFIG_KEY.matcher(key).matches()) {
            return mobileMount(route, key);
        }
        if ("h5".equals(client) && desktop.matches()) {
            return mount(route, desktop.group(1), true, PageMode.LIST);
        }
        return null;
    }

    private Mount desktopMount(UriComponents route, String key) {
        String mode = route.getQueryParams().getFirst("runtimeOpenMode");
        String pageKey = StringUtils.trimToNull(route.getQueryParams().getFirst("pageKey"));
        PageMode pageMode = "CREATE_FORM".equalsIgnoreCase(mode) ? PageMode.CREATE
                : !StringUtils.defaultIfBlank(pageKey, "list").equals("list") ? PageMode.CUSTOM : PageMode.LIST;
        return mount(route, key, false, pageMode);
    }

    private Mount mobileMount(UriComponents route, String key) {
        String mode = StringUtils.defaultString(route.getQueryParams().getFirst("mode")).toLowerCase(Locale.ROOT);
        return mount(route, key, true, switch (mode) {
            case "create" -> PageMode.CREATE;
            case "detail" -> PageMode.DETAIL;
            case "edit" -> PageMode.EDIT;
            default -> PageMode.LIST;
        });
    }

    private Mount mount(UriComponents route, String configKey, boolean mobile, PageMode mode) {
        return new Mount(configKey, mobile, mode, numericParam(route, "appId"), numericParam(route, "applicationId"),
                mobile && mode == PageMode.CREATE && "1".equals(route.getQueryParams().getFirst("flow")),
                route.getQueryParams().getFirst("process"));
    }

    private Long numericParam(UriComponents route, String name) {
        String value = route.getQueryParams().getFirst(name);
        if (StringUtils.isBlank(value)) {
            return null;
        }
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private enum PageMode {
        LIST(null),
        CREATE("此入口用于填写表单"),
        DETAIL("此入口直接打开单据表单"),
        EDIT("此入口直接打开单据表单"),
        CUSTOM("此入口使用自定义页面布局");

        private final String nonListReason;

        PageMode(String nonListReason) {
            this.nonListReason = nonListReason;
        }
    }

    private record Mount(String configKey, boolean mobile, PageMode mode, Long appId, Long applicationId,
                         boolean createAndSubmit, String createProcess) {
    }
}
