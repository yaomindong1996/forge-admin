package com.mdframe.forge.plugin.generator.service.fieldacl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mdframe.forge.plugin.generator.domain.entity.AiCrudConfig;
import com.mdframe.forge.plugin.generator.mapper.AiCrudConfigMapper;
import com.mdframe.forge.plugin.generator.service.AiCrudConfigService;
import com.mdframe.forge.plugin.generator.util.DynamicQueryGenerator;
import com.mdframe.forge.starter.core.enums.EnableStatus;
import com.mdframe.forge.starter.core.exception.BusinessException;
import com.mdframe.forge.starter.datascope.fieldacl.FieldAclCatalog;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
@RequiredArgsConstructor
class LowcodeFieldAclTargetProvider implements FieldAclCatalog.TargetProvider {

    private static final Set<String> TECHNICAL_FIELDS = Set.of(
            "id", "tenantId", "delFlag", "createBy", "createTime", "createDept", "updateBy", "updateTime",
            "action", "actions", "operation");

    private final AiCrudConfigMapper configMapper;
    private final AiCrudConfigService configService;
    private final ObjectMapper objectMapper;

    @Override
    public List<FieldAclCatalog.Target> listTargets(Long tenantId) {
        if (tenantId == null) {
            return List.of();
        }
        return configMapper.selectFieldAclTargets(tenantId).stream().map(config -> target(config, List.of())).toList();
    }

    @Override
    public FieldAclCatalog.Target findTarget(Long tenantId, String objectCode) {
        if (tenantId == null) {
            return null;
        }
        AiCrudConfig config = configMapper.selectByConfigKey(tenantId, objectCode);
        if (!supports(config)) {
            return null;
        }
        AiCrudConfig runtime = configService.resolvePublishedRuntimeConfig(config);
        return target(runtime, fields(runtime));
    }

    private boolean supports(AiCrudConfig config) {
        return config != null && "CONFIG".equals(config.getMode()) && !EnableStatus.ENABLED.matches(config.getStatus())
                && (!"LOWCODE".equals(config.getBuildMode()) || "PUBLISHED".equals(config.getPublishStatus()));
    }

    private FieldAclCatalog.Target target(AiCrudConfig config, List<FieldAclCatalog.Field> fields) {
        String label = StringUtils.firstNonBlank(config.getMenuName(), config.getObjectName(), config.getAppName(),
                config.getTableComment(), config.getConfigKey());
        return new FieldAclCatalog.Target(config.getConfigKey(), label, FieldAclCatalog.Source.LOWCODE, fields);
    }

    private List<FieldAclCatalog.Field> fields(AiCrudConfig config) {
        JsonNode model = schema(config.getModelSchema());
        String primaryKey = StringUtils.firstNonBlank(config.getPrimaryKeyField(), model.path("primaryKey").path("field").asText(), "id");
        Map<String, FieldAclCatalog.Field> fields = new LinkedHashMap<>();
        Map<String, String> aliases = new LinkedHashMap<>();
        for (JsonNode item : model.path("fields")) {
            String field = firstText(item, "field", "fieldCode");
            String columnName = firstText(item, "columnName");
            if (field != null && columnName != null) {
                aliases.put(columnName, field);
                aliases.put(DynamicQueryGenerator.snakeToCamel(columnName), field);
            }
        }
        for (JsonNode schema : List.of(model.path("fields"), schema(config.getEditSchema()),
                schema(config.getColumnsSchema()), schema(config.getSearchSchema()))) {
            if (schema.isArray()) {
                schema.forEach(item -> register(fields, aliases, primaryKey, item));
            }
        }
        return List.copyOf(fields.values());
    }

    private void register(Map<String, FieldAclCatalog.Field> fields, Map<String, String> aliases,
                          String primaryKey, JsonNode node) {
        String key = firstText(node, "field", "fieldCode", "prop", "dataIndex", "key");
        if (key == null) {
            return;
        }
        String code = aliases.getOrDefault(key, key);
        if (!primaryKey.equals(code) && !TECHNICAL_FIELDS.contains(DynamicQueryGenerator.snakeToCamel(code))
                && !"action".equals(node.path("type").asText())) {
            String label = StringUtils.defaultIfBlank(firstText(node, "label", "title", "fieldName"), code);
            String type = firstText(node, "componentType", "type", "dataType");
            JsonNode required = node.path("required");
            fields.merge(code, new FieldAclCatalog.Field(code, label, type, required.isBoolean() ? required.asBoolean() : null),
                    LowcodeFieldAclTargetProvider::mergeFieldMetadata);
        }
    }

    private static FieldAclCatalog.Field mergeFieldMetadata(FieldAclCatalog.Field field, FieldAclCatalog.Field fallback) {
        return new FieldAclCatalog.Field(field.code(), field.label(), StringUtils.firstNonBlank(field.type(), fallback.type()),
                field.required() != null ? field.required() : fallback.required());
    }

    private JsonNode schema(String json) {
        try {
            return StringUtils.isBlank(json) ? objectMapper.createObjectNode() : objectMapper.readTree(json);
        } catch (JsonProcessingException exception) {
            throw new BusinessException("页面字段定义无法读取");
        }
    }

    private static String firstText(JsonNode node, String... keys) {
        for (String key : keys) {
            String value = node.path(key).asText();
            if (StringUtils.isNotBlank(value)) {
                return value;
            }
        }
        return null;
    }
}
