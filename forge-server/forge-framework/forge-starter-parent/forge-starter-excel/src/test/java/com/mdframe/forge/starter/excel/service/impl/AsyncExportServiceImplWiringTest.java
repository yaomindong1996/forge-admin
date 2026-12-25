package com.mdframe.forge.starter.excel.service.impl;

import com.mdframe.forge.starter.excel.core.DynamicExportEngine;
import com.mdframe.forge.starter.excel.service.AsyncExportService;
import com.mdframe.forge.starter.tenant.datasource.TenantBusinessDataSourceTaskDecorator;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class AsyncExportServiceImplWiringTest {

    @Test
    void createsExportServiceWhenBusinessDataSourceDecoratorIsAbsent() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.register(ExportEngineConfig.class, AsyncExportServiceImpl.class);
            context.refresh();

            assertThat(context.getBean(AsyncExportService.class)).isInstanceOf(AsyncExportServiceImpl.class);
            assertThat(context.getBeanProvider(TenantBusinessDataSourceTaskDecorator.class).getIfAvailable()).isNull();
        }
    }

    @Test
    void createsExportServiceWhenBusinessDataSourceDecoratorIsPresent() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.register(ExportEngineConfig.class, DecoratorConfig.class, AsyncExportServiceImpl.class);
            context.refresh();

            assertThat(context.getBean(AsyncExportService.class)).isInstanceOf(AsyncExportServiceImpl.class);
            assertThat(context.getBean(TenantBusinessDataSourceTaskDecorator.class)).isNotNull();
        }
    }

    @Configuration
    static class ExportEngineConfig {
        @Bean
        DynamicExportEngine dynamicExportEngine() {
            return mock(DynamicExportEngine.class);
        }
    }

    @Configuration
    static class DecoratorConfig {
        @Bean
        TenantBusinessDataSourceTaskDecorator tenantBusinessDataSourceTaskDecorator() {
            return new TenantBusinessDataSourceTaskDecorator();
        }
    }
}
