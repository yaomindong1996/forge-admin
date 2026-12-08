package com.mdframe.forge.admin.fieldacl;

import cn.hutool.extra.spring.SpringUtil;
import com.baomidou.mybatisplus.core.incrementer.DefaultIdentifierGenerator;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mdframe.forge.business.core.purchase.controller.SamplePurchaseOrderController;
import com.mdframe.forge.business.core.purchase.mapper.SamplePurchaseOrderMapper;
import com.mdframe.forge.business.core.purchase.service.impl.SamplePurchaseOrderServiceImpl;
import com.mdframe.forge.flow.client.FlowClient;
import com.mdframe.forge.plugin.generator.controller.AiCrudConfigController;
import com.mdframe.forge.plugin.generator.controller.BusinessFlowController;
import com.mdframe.forge.plugin.generator.controller.DynamicCrudController;
import com.mdframe.forge.plugin.generator.domain.entity.AiCrudConfig;
import com.mdframe.forge.plugin.generator.domain.entity.AiCrudConfigVersion;
import com.mdframe.forge.plugin.generator.service.formula.FormulaExecutionEngine;
import com.mdframe.forge.plugin.generator.manager.DynamicCrudCreateManager;
import com.mdframe.forge.plugin.generator.mapper.AiCrudConfigMapper;
import com.mdframe.forge.plugin.generator.mapper.AiCrudConfigVersionMapper;
import com.mdframe.forge.plugin.generator.mapper.AiCrudExportTaskMapper;
import com.mdframe.forge.plugin.generator.service.AiCrudConfigService;
import com.mdframe.forge.plugin.generator.service.AiPageTemplateService;
import com.mdframe.forge.plugin.generator.service.DynamicCrudAsyncExportWorker;
import com.mdframe.forge.plugin.generator.service.DynamicCrudExcelService;
import com.mdframe.forge.plugin.generator.service.DynamicCrudRepository;
import com.mdframe.forge.plugin.generator.service.DynamicCrudService;
import com.mdframe.forge.plugin.generator.service.DynamicDataScopeService;
import com.mdframe.forge.plugin.generator.service.businessapp.BusinessApplicationRuntimeConfigOverlayService;
import com.mdframe.forge.plugin.generator.service.businessapp.BusinessDocumentConfigService;
import com.mdframe.forge.plugin.generator.service.businessapp.BusinessEventPublisher;
import com.mdframe.forge.plugin.generator.service.businessapp.BusinessFlowService;
import com.mdframe.forge.plugin.generator.service.formula.StoredAggregateRefreshService;
import com.mdframe.forge.plugin.generator.service.formula.StoredFormulaRuntime;
import com.mdframe.forge.plugin.generator.service.crypto.LowcodeEncryptConfigParser;
import com.mdframe.forge.plugin.generator.service.excel.DynamicCrudExcelValueAdapter;
import com.mdframe.forge.plugin.generator.service.fieldacl.LowcodePermissionPreviewProvider;
import com.mdframe.forge.plugin.generator.service.fieldacl.LowcodeRuntimeOperations;
import com.mdframe.forge.plugin.generator.service.formula.VirtualFormulaRuntime;
import com.mdframe.forge.plugin.generator.service.lowcode.LowcodePolicyService;
import com.mdframe.forge.plugin.generator.service.lowcode.runtime.LowcodeRuntimeDataSourceContext;
import com.mdframe.forge.plugin.generator.service.lowcode.runtime.LowcodeRuntimeDataSourceResolver;
import com.mdframe.forge.plugin.generator.service.lowcode.runtime.PostgreSqlRuntimeDatabaseDialect;
import com.mdframe.forge.plugin.generator.service.lowcode.runtime.RuntimeDatabaseDialectFactory;
import com.mdframe.forge.plugin.generator.service.lowcode.runtime.RuntimeJdbcTemplateProvider;
import com.mdframe.forge.plugin.generator.service.printing.PrintRuntimeActionProjectionService;
import com.mdframe.forge.plugin.generator.vo.businessapp.BusinessFlowBindingVO;
import com.mdframe.forge.plugin.generator.vo.businessapp.BusinessFlowRuntimeVO;
import com.mdframe.forge.starter.datascope.service.IDataScopeService;
import com.mdframe.forge.starter.datascope.service.IFieldPermissionService;
import com.mdframe.forge.starter.excel.spi.ExcelConfigProvider;
import com.mdframe.forge.starter.file.core.FileManager;
import com.mdframe.forge.starter.tenant.interceptor.TenantInterceptor;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import javax.sql.DataSource;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@Configuration(proxyBeanMethods = false)
@ComponentScan(basePackageClasses = LowcodePermissionPreviewProvider.class)
@Import({SpringUtil.class, LowcodePolicyService.class, DynamicCrudController.class, PortalPermissionPreviewFixture.class,
        SamplePurchaseOrderController.class})
class LowcodePermissionPreviewFixture implements WebMvcConfigurer {

    static final String CONFIG_KEY = "preview_purchase";
    private static final String OBJECT_CODE = "purchase_record";
    private static final String RUNTIME_MODEL = """
            {"policies":{"dataScope":"FOLLOW_SYSTEM","flowRelatedVisible":false,"regionField":"regionCode","regionColumn":"region_code"},"fields":[
                 {"field":"title","columnName":"title","label":"采购单号"},
                 {"field":"phone","columnName":"phone","label":"联系人手机"},
                 {"field":"secretAmount","columnName":"secret_amount","label":"采购金额"},
                 {"field":"status","columnName":"status","label":"状态"}]}
            """;
    private static final String RUNTIME_COLUMNS = """
            [{"prop":"title","label":"采购单号"},{"prop":"phone","label":"联系人手机"},
             {"prop":"secretAmount","label":"采购金额"}]
            """;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new TenantInterceptor()).order(10)
                .excludePathPatterns(RoleFieldPermissionFixture.FIXTURE_SESSION);
    }

    @Bean
    AiCrudConfigMapper lowcodeConfigMapper() {
        AiCrudConfigMapper mapper = mock(AiCrudConfigMapper.class);
        when(mapper.selectByConfigKey(1L, CONFIG_KEY)).thenReturn(config(CONFIG_KEY, "PUBLISHED"));
        when(mapper.selectByConfigKey(1L, CONFIG_KEY + "_draft")).thenReturn(config(CONFIG_KEY + "_draft", "DRAFT"));
        return mapper;
    }

    @Bean
    AiCrudConfigService lowcodeConfigs(ObjectMapper json, ObjectProvider<IFieldPermissionService> permissions) {
        AiCrudConfigVersionMapper versions = mock(AiCrudConfigVersionMapper.class);
        AiCrudConfigVersion release = new AiCrudConfigVersion();
        release.setModelSchema(RUNTIME_MODEL);
        release.setOptions("{\"showExport\":true}");
        release.setColumnsSchema(RUNTIME_COLUMNS);
        release.setPageSchema("{\"layoutType\":\"simple-crud\"}");
        release.setSearchSchema("[]");
        release.setEditSchema("""
                [{"field":"title","label":"采购单号","type":"input"},
                 {"field":"phone","label":"联系人手机","type":"input"},
                 {"field":"secretAmount","label":"采购金额","type":"number"}]
                """);
        release.setApiConfig("""
                {"list":"get@/ai/crud/preview_purchase/page","detail":"get@/ai/crud/preview_purchase/:id",
                 "export":"post@/ai/crud/preview_purchase/export","create":"post@/ai/crud/preview_purchase",
                 "update":"put@/ai/crud/preview_purchase","delete":"delete@/ai/crud/preview_purchase/:id"}
                """);
        when(versions.selectVersionByNo(1L, 43L, 1)).thenReturn(release);
        return new AiCrudConfigService(json, null, null, mock(BusinessDocumentConfigService.class),
                versions, mock(AiPageTemplateService.class), permissions);
    }

    @Bean
    BusinessApplicationRuntimeConfigOverlayService previewApplicationOverlay() {
        return mock(BusinessApplicationRuntimeConfigOverlayService.class);
    }

    @Bean
    AiCrudConfigController lowcodeRenderController(AiCrudConfigService configs, LowcodeRuntimeOperations operations,
                                                    BusinessApplicationRuntimeConfigOverlayService applicationOverlay) {
        var printingOverlay = mock(PrintRuntimeActionProjectionService.class);
        when(printingOverlay.overlay(anyString(), nullable(Long.class), nullable(String.class), any(), anyBoolean()))
                .thenAnswer(call -> call.getArgument(3));
        return new AiCrudConfigController(configs, null, null, null, null, applicationOverlay, printingOverlay, operations);
    }

    private static AiCrudConfig config(String key, String status) {
        AiCrudConfig config = new AiCrudConfig();
        config.setId(43L);
        config.setTenantId(1L);
        config.setConfigKey(key);
        config.setObjectCode(OBJECT_CODE);
        config.setTableName(CONFIG_KEY);
        config.setMode("CONFIG");
        config.setBuildMode("LOWCODE");
        config.setStatus("0");
        config.setPublishStatus(status);
        config.setPublishedVersion(1);
        config.setModelSchema("{\"policies\":{\"dataScope\":\"TENANT\"},\"fields\":[{\"field\":\"draftOnly\"}]}");
        config.setOptions("{\"showExport\":false}");
        return config;
    }

    @Bean
    LowcodeRuntimeDataSourceResolver runtimeSource() {
        LowcodeRuntimeDataSourceResolver resolver = mock(LowcodeRuntimeDataSourceResolver.class);
        when(resolver.resolve(any(AiCrudConfig.class))).thenAnswer(call -> {
            AiCrudConfig config = call.getArgument(0);
            LowcodeRuntimeDataSourceContext context = LowcodeRuntimeDataSourceContext.master(config.getTableName());
            context.setDbType("PostgreSQL");
            return context;
        });
        return resolver;
    }

    @Bean
    DynamicCrudRepository lowcodeRepository(DataSource source, LowcodeRuntimeDataSourceResolver resolver) {
        JdbcTemplate jdbc = new JdbcTemplate(source);
        NamedParameterJdbcTemplate named = new NamedParameterJdbcTemplate(jdbc);
        return new DynamicCrudRepository(named, new RuntimeJdbcTemplateProvider(jdbc, named, resolver),
                new RuntimeDatabaseDialectFactory(List.of(new PostgreSqlRuntimeDatabaseDialect())));
    }

    @Bean
    DynamicDataScopeService lowcodeScopes(IDataScopeService scopes, DynamicCrudRepository repository,
                                         ObjectMapper json, LowcodePolicyService policies) {
        return new DynamicDataScopeService(scopes, repository, json, policies, null);
    }

    @Bean
    DynamicCrudService lowcodeCrud(DynamicCrudRepository repository, AiCrudConfigService configs,
                                   ObjectMapper json, DynamicDataScopeService scopes,
                                   LowcodeRuntimeDataSourceResolver resolver, IFieldPermissionService permissions) {
        return new DynamicCrudService(repository, configs, json, null, null, null,
                new LowcodeEncryptConfigParser(json), scopes, mock(BusinessDocumentConfigService.class), null,
                mock(StoredAggregateRefreshService.class), new StoredFormulaRuntime(mock(FormulaExecutionEngine.class), json),
                mock(VirtualFormulaRuntime.class), resolver, null, permissions);
    }

    @Bean
    DynamicCrudExcelService lowcodeExcel(DynamicCrudService crud, ObjectMapper json, IDataScopeService scopes,
                                         ObjectProvider<ExcelConfigProvider> excelConfig,
                                         ObjectProvider<DynamicCrudAsyncExportWorker> worker,
                                         ObjectProvider<IFieldPermissionService> permissions) {
        return new DynamicCrudExcelService(crud, json, new DynamicCrudExcelValueAdapter(json, null), excelConfig,
                worker, mock(AiCrudExportTaskMapper.class), mock(FileManager.class), scopes, permissions);
    }

    @Bean
    DynamicCrudCreateManager createManager(DynamicCrudService crud, BusinessEventPublisher events,
                                           PlatformTransactionManager transactions) {
        return new DynamicCrudCreateManager(crud, events, transactions);
    }

    @Bean
    BusinessFlowService previewBusinessFlows() {
        BusinessFlowService flows = mock(BusinessFlowService.class);
        BusinessFlowBindingVO binding = new BusinessFlowBindingVO();
        binding.setFlowModelKey("purchase_approval");
        binding.setStartMode("MANUAL");
        when(flows.getFlowBinding(OBJECT_CODE)).thenReturn(binding);
        when(flows.getBusinessStartConfig(OBJECT_CODE)).thenReturn(java.util.Map.of());
        when(flows.startDocumentFlow(any())).thenReturn(new BusinessFlowRuntimeVO());
        when(flows.completeBusinessTask(any())).thenReturn(new BusinessFlowRuntimeVO());
        return flows;
    }

    @Bean
    BusinessFlowController previewFlowController(BusinessFlowService service) {
        return new BusinessFlowController(service, null, null);
    }

    @Bean
    SamplePurchaseOrderMapper samplePurchases(SqlSessionTemplate session) {
        return session.getMapper(SamplePurchaseOrderMapper.class);
    }

    @Bean
    SamplePurchaseOrderServiceImpl samplePurchaseService() {
        return new SamplePurchaseOrderServiceImpl(mock(FlowClient.class), DefaultIdentifierGenerator.getInstance(), null);
    }

    @Bean
    BusinessEventPublisher businessEvents() {
        return mock(BusinessEventPublisher.class);
    }
}
