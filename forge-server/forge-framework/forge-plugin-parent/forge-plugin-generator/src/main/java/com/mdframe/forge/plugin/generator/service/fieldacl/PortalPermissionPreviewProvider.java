package com.mdframe.forge.plugin.generator.service.fieldacl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.mdframe.forge.plugin.generator.service.businessapp.BusinessApplicationRuntimeService;
import com.mdframe.forge.plugin.generator.vo.businessapp.BusinessApplicationObjectVO;
import com.mdframe.forge.plugin.generator.vo.businessapp.BusinessApplicationRuntimeVO;
import com.mdframe.forge.starter.core.exception.BusinessException;
import com.mdframe.forge.starter.core.session.LoginUser;
import com.mdframe.forge.starter.datascope.preview.RuntimePagePermissionPreviewProvider;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponents;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/** 只从正式门户的可达页面解析对象区块。 */
@Component
@RequiredArgsConstructor
class PortalPermissionPreviewProvider implements RuntimePagePermissionPreviewProvider {

    private static final Pattern PORTAL_PATH = Pattern.compile("^/?app/([\\w-]{2,64})/?$");
    private static final Pattern CONFIG_KEY = Pattern.compile("^[\\w-]+$");
    private static final String PORTAL_RUNTIME = "/ai/business/application/portal/";
    private static final String PORTAL_PERMISSION = "ai:businessApplication:portal";
    private static final String WORKBENCH = "system:workbench";
    private static final Map<String, String> SYSTEM_PAGES = Map.of(WORKBENCH, "个人工作台",
            "system:todo", "我的待办", "system:done", "我已办的", "system:sent", "我发送的",
            "system:cc", "抄送我的", "system:messages", "通知公告");
    private static final Set<String> DATA_TYPES = Set.of(
            "AiCrudPage", "AiForm", "AiTable", "data-table", "search-form", "detail-info", "business-list", "business-form");
    private static final Set<String> CHILD_CONTAINERS = Set.of("box-layout", "panel-box", "card");

    private final BusinessApplicationRuntimeService runtime;
    private final LowcodePermissionPreviewProvider lowcode;
    private final ObjectMapper json;

    @Override
    public Optional<Preview> resolve(String resourcePath, LoginUser subject) {
        if (StringUtils.isBlank(resourcePath) || !Set.of("pc", "h5").contains(subject.getUserClient())) {
            return Optional.empty();
        }
        UriComponents route = parseRoute(resourcePath);
        if (route == null || route.getHost() != null || route.getScheme() != null || route.getPath() == null) {
            return Optional.empty();
        }
        var match = PORTAL_PATH.matcher(route.getPath());
        if (!match.matches()) {
            return Optional.empty();
        }
        String identifier = match.group(1);
        String path = PORTAL_RUNTIME + identifier + "/runtime";
        BusinessApplicationRuntimeVO published;
        try {
            published = runtime.runtimeForPermissionPreview(identifier, subject);
        } catch (BusinessException e) {
            return Optional.of(unavailable(path, e.getMessage()));
        }
        return Optional.of(project(route, path, published, subject));
    }

    private Preview project(UriComponents route, String apiPath, BusinessApplicationRuntimeVO published,
                            LoginUser subject) {
        JsonNode builder = builder(published);
        boolean mobile = "h5".equals(subject.getUserClient()) || "h5".equals(route.getQueryParams().getFirst("display"));
        String requested = StringUtils.trimToNull(route.getQueryParams().getFirst("pageId"));
        String pageId = requested == null ? text(builder, "homePageId") : requested;
        Entry entry = new Entry(apiPath, PORTAL_PERMISSION, null);
        if (!mobile && pageId != null && SYSTEM_PAGES.containsKey(pageId)) {
            return systemPage(pageId, entry);
        }
        JsonNode node = findNode(builder, pageId, mobile);
        if (node == null && mobile && requested == null) {
            node = findNode(builder, null, true);
        }
        if (node == null) {
            if (!mobile && requested == null) {
                return systemPage(WORKBENCH, entry);
            }
            return unavailable(apiPath, "该成员无法打开所选门户页面");
        }
        JsonNode page = builder.path("pages").path(node.path("id").asText());
        String title = StringUtils.firstNonBlank(text(node, "title"), text(page, "title"));
        if (isExternal(page, node, published)) {
            return new Preview(title, entry, "外部页面的数据范围和操作权限由目标系统控制", List.of());
        }
        List<Section> sections = sections(page, node, published.getObjects(), subject, published.getApplication().getId());
        String note = sections.isEmpty() ? "当前门户页的区块使用独立的运行规则" : null;
        return new Preview(title, entry, note, sections);
    }

    private Preview systemPage(String pageId, Entry entry) {
        if ("system:todo".equals(pageId)) {
            return new Preview(SYSTEM_PAGES.get(pageId), entry, null,
                    List.of(FlowTaskPermissionPreviewProvider.todoSection()));
        }
        return new Preview(SYSTEM_PAGES.get(pageId), entry, "按门户内系统页面的业务权限查询", List.of());
    }

    private Preview unavailable(String path, String reason) {
        return new Preview(null, new Entry(path, PORTAL_PERMISSION, reason), reason, List.of());
    }

    private List<Section> sections(JsonNode page, JsonNode node, List<BusinessApplicationObjectVO> objects,
                                   LoginUser subject, Long applicationId) {
        List<JsonNode> blocks = blocks(page);
        List<Section> sections = new ArrayList<>();
        JsonNode nodeRef = objectRef(node);
        for (JsonNode block : blocks) {
            collectSections(block, nodeRef, objects, subject, sections, applicationId);
        }
        if ("object".equals(node.path("pageType").asText())
                && blocks.stream().map(this::blockType).noneMatch(DATA_TYPES::contains)) {
            addSection(sections, nodeRef, json.createObjectNode(), objects, subject, false, null, applicationId);
        }
        return List.copyOf(sections);
    }

    private void collectSections(JsonNode block, JsonNode nodeRef, List<BusinessApplicationObjectVO> objects,
                                 LoginUser subject, List<Section> sections, Long applicationId) {
        String type = blockType(block);
        boolean form = "AiForm".equals(type) || "business-form".equals(type);
        if (form || "AiCrudPage".equals(type) || "business-list".equals(type)) {
            JsonNode reference = objectRef(block);
            addSection(sections, reference == null ? nodeRef : reference, block.path("props"),
                    objects, subject, form, text(block, "id"), applicationId);
        } else if (CHILD_CONTAINERS.contains(type)) {
            for (JsonNode child : block.path("children")) {
                collectSections(child, nodeRef, objects, subject, sections, applicationId);
            }
        }
    }

    private void addSection(List<Section> sections, JsonNode reference, JsonNode props,
                            List<BusinessApplicationObjectVO> objects, LoginUser subject, boolean form, String blockId,
                            Long applicationId) {
        BusinessApplicationObjectVO object = resolveObject(reference, objects);
        if (object == null) {
            return;
        }
        ObjectNode options = props instanceof ObjectNode existing ? existing.deepCopy() : json.createObjectNode();
        if (form || (!options.path("formOnly").isBoolean() && isForm(reference))) {
            options.put("formOnly", true);
        }
        String key = StringUtils.defaultIfBlank(blockId, object.getConfigKey()) + ":" + sections.size();
        String title = StringUtils.firstNonBlank(text(props, "title"), text(props, "formOnlyTitle"),
                object.getObjectName(), object.getConfigKey());
        try {
            sections.add(lowcode.describePortalBlock(key, title, object.getConfigKey(), options, subject, applicationId));
        } catch (BusinessException e) {
            sections.add(new Section(key, title, null, null, new Scope("UNAVAILABLE", e.getMessage()), List.of()));
        }
    }

    private BusinessApplicationObjectVO resolveObject(JsonNode ref, List<BusinessApplicationObjectVO> objects) {
        if (ref == null) {
            return null;
        }
        String id = StringUtils.firstNonBlank(text(ref, "objectId"), text(ref, "id"));
        String code = text(ref, "objectCode");
        String configKey = text(ref, "configKey");
        return objects.stream().filter(object -> matchesReference(object, id, code, configKey)).findFirst().orElse(null);
    }

    private boolean matchesReference(BusinessApplicationObjectVO object, String id, String code, String configKey) {
        String publishedKey = object.getConfigKey();
        if (publishedKey == null || !CONFIG_KEY.matcher(publishedKey).matches()
                || (configKey != null && !configKey.equals(publishedKey))) {
            return false;
        }
        if (id != null || code != null) {
            return (id != null && id.equals(Objects.toString(object.getObjectId(), null)))
                    || (code != null && code.equals(object.getObjectCode()));
        }
        return configKey != null;
    }

    private JsonNode objectRef(JsonNode source) {
        for (JsonNode ref : List.of(source.path("objectRef"), source.path("props").path("objectRef"),
                source.path("props").path("runtimeObjectRef"))) {
            if (ref.isObject()) {
                return ref;
            }
        }
        return null;
    }

    private boolean isForm(JsonNode reference) {
        String mode = reference.path("pageMode").asText().trim().toLowerCase(Locale.ROOT);
        return "form".equals(mode) || ("form".equals(reference.path("pageKey").asText())
                && !Set.of("list", "crud", "list-form").contains(mode));
    }

    private List<JsonNode> blocks(JsonNode page) {
        JsonNode layout = page.path("layout");
        JsonNode grid = layout.path("gridLayout").path("items");
        JsonNode items = grid.isArray() && !grid.isEmpty() ? grid : layout.path("items");
        List<JsonNode> result = new ArrayList<>();
        if (items.isArray()) {
            items.forEach(result::add);
        }
        return result;
    }

    private String blockType(JsonNode block) {
        return StringUtils.defaultString(StringUtils.firstNonBlank(text(block, "blockType"), text(block, "type")));
    }

    private boolean isExternal(JsonNode page, JsonNode node, BusinessApplicationRuntimeVO published) {
        if (StringUtils.firstNonBlank(text(page, "externalUrl"), text(page, "url"), text(node, "externalUrl")) != null) {
            return true;
        }
        JsonNode ref = node.path("entryRef");
        String id = StringUtils.firstNonBlank(text(ref, "entryId"), text(ref, "id"));
        return id != null && published.getEntries().stream().anyMatch(entry ->
                id.equals(Objects.toString(entry.getId(), null)) && StringUtils.isNotBlank(entry.getEntryUrl()));
    }

    private JsonNode findNode(JsonNode builder, String pageId, boolean mobile) {
        for (JsonNode node : builder.path("nodes")) {
            if ("page".equalsIgnoreCase(node.path("type").asText()) && (pageId == null || pageId.equals(text(node, "id")))
                    && mountsOnClient(node, mobile)) {
                return node;
            }
        }
        return null;
    }

    private boolean mountsOnClient(JsonNode node, boolean mobile) {
        String target = StringUtils.firstNonBlank(text(node, "mountTarget"),
                text(node.path("settings"), "mountTarget"), "ADMIN").toUpperCase(Locale.ROOT);
        return switch (target) {
            case "BOTH", "ALL" -> true;
            case "MOBILE", "H5" -> mobile;
            case "NONE", "API" -> false;
            default -> !mobile;
        };
    }

    private JsonNode builder(BusinessApplicationRuntimeVO published) {
        try {
            return json.readTree(published.getApplication().getOptions()).path("inAppBuilder");
        } catch (JsonProcessingException e) {
            throw new BusinessException("无法读取门户发布页面");
        }
    }

    private UriComponents parseRoute(String path) {
        try {
            return UriComponentsBuilder.fromUriString(path).build();
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static String text(JsonNode node, String key) {
        return StringUtils.trimToNull(node.path(key).asText(null));
    }
}
