package com.mdframe.forge.plugin.generator.service.fieldacl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mdframe.forge.plugin.generator.domain.entity.AiCrudConfig;
import com.mdframe.forge.plugin.generator.mapper.AiCrudConfigMapper;
import com.mdframe.forge.plugin.generator.service.AiCrudConfigService;
import com.mdframe.forge.starter.datascope.fieldacl.FieldAclCatalog;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LowcodeFieldAclTargetProviderTest {

    private final AiCrudConfigMapper mapper = mock(AiCrudConfigMapper.class);
    private final AiCrudConfigService configs = mock(AiCrudConfigService.class);
    private final LowcodeFieldAclTargetProvider catalog = new LowcodeFieldAclTargetProvider(mapper, configs, new ObjectMapper());

    @Test
    void registersPublishedBusinessFieldsUnderTheirCanonicalRuntimeNames() {
        AiCrudConfig live = configuration("PUBLISHED");
        AiCrudConfig published = configuration("PUBLISHED");
        published.setModelSchema("""
                {"primaryKey":{"field":"orderId"},"fields":[
                 {"field":"orderId"},{"field":"tenant_id"},
                 {"field":"purchaseAmount","columnName":"cost_in_cents","label":"采购金额"}]}
                """);
        published.setColumnsSchema("""
                [{"prop":"cost_in_cents","label":"金额"},{"prop":"operation","type":"action"}]
                """);
        published.setEditSchema("""
                [{"field":"purchaseAmount","type":"money","required":true}]
                """);
        when(mapper.selectFieldAclTargets(2L)).thenReturn(List.of(live));
        when(mapper.selectByConfigKey(2L, "purchase_order")).thenReturn(live);
        when(configs.resolvePublishedRuntimeConfig(live)).thenReturn(published);

        assertThat(catalog.listTargets(2L)).containsExactly(
                new FieldAclCatalog.Target("purchase_order", "采购管理", FieldAclCatalog.Source.LOWCODE, List.of()));
        assertThat(catalog.findTarget(2L, "purchase_order").fields()).containsExactly(
                new FieldAclCatalog.Field("purchaseAmount", "采购金额", "money", true));
        assertThat(catalog.findTarget(3L, "purchase_order")).isNull();
    }

    @Test
    void excludesUnpublishedAppConfigurations() {
        when(mapper.selectByConfigKey(2L, "purchase_order")).thenReturn(configuration("DRAFT"));
        assertThat(catalog.findTarget(2L, "purchase_order")).isNull();
    }

    private static AiCrudConfig configuration(String publicationStatus) {
        AiCrudConfig config = new AiCrudConfig();
        config.setConfigKey("purchase_order");
        config.setMenuName("采购管理");
        config.setMode("CONFIG");
        config.setBuildMode("LOWCODE");
        config.setPublishStatus(publicationStatus);
        config.setStatus("0");
        return config;
    }
}
