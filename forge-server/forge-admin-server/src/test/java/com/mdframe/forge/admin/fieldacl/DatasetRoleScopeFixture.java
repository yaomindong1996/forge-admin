package com.mdframe.forge.admin.fieldacl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mdframe.forge.plugin.data.controller.DataDatasetRuntimeController;
import com.mdframe.forge.plugin.data.entity.DataConnection;
import com.mdframe.forge.plugin.data.entity.DataDataset;
import com.mdframe.forge.plugin.data.entity.DataDatasetField;
import com.mdframe.forge.plugin.data.mapper.DataDatasetAclMapper;
import com.mdframe.forge.plugin.data.mapper.DataDatasetRowScopeMapper;
import com.mdframe.forge.plugin.data.mapper.DataDimensionItemMapper;
import com.mdframe.forge.plugin.data.mapper.DataDimensionMapper;
import com.mdframe.forge.plugin.data.service.DataConnectionService;
import com.mdframe.forge.plugin.data.service.DataDatasetFieldService;
import com.mdframe.forge.plugin.data.service.DataDatasetRuntimeService;
import com.mdframe.forge.plugin.data.service.DataDatasetService;
import com.mdframe.forge.plugin.data.service.DataQueryExecutor;
import com.mdframe.forge.plugin.data.service.impl.DataDatasetAccessServiceImpl;
import com.mdframe.forge.plugin.data.service.impl.DataDatasetRowScopeServiceImpl;
import com.mdframe.forge.plugin.data.support.DataDatasetFieldViewAssembler;
import com.mdframe.forge.plugin.data.support.DataQueryRuntimeCache;
import com.mdframe.forge.plugin.data.support.DatasetParamSchemaParser;
import com.mdframe.forge.plugin.data.support.DbDialectFactory;
import com.mdframe.forge.plugin.data.support.JdbcDataSourceProvider;
import com.mdframe.forge.plugin.data.support.MySqlDialect;
import com.mdframe.forge.plugin.data.support.PostgreSqlDialect;
import com.mdframe.forge.plugin.data.support.SqlParameterBinder;
import com.mdframe.forge.plugin.data.support.SqlSafetyValidator;
import com.mdframe.forge.plugin.data.support.SqlServerDialect;
import com.mdframe.forge.starter.cache.service.ICacheService;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabase;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@Configuration(proxyBeanMethods = false)
@Import({RolePermissionPreviewFixture.class, DataDatasetRuntimeController.class, DataDatasetRuntimeService.class,
        DataDatasetAccessServiceImpl.class, DataDatasetRowScopeServiceImpl.class, DataQueryExecutor.class,
        DataQueryRuntimeCache.class, DataDatasetFieldViewAssembler.class, DbDialectFactory.class, MySqlDialect.class,
        PostgreSqlDialect.class, SqlServerDialect.class, SqlSafetyValidator.class, SqlParameterBinder.class})
class DatasetRoleScopeFixture {
    static final long TABLE_DATASET = 801L;
    static final long SQL_DATASET = 802L;
    static final long SQL_WITHOUT_SCOPE = 803L;

    @Bean
    DataDatasetRowScopeMapper datasetRowScopeMapper(SqlSessionTemplate template) throws IOException {
        String path = "mapper/DataDatasetRowScopeMapper.xml";
        var configuration = template.getConfiguration();
        try (InputStream xml = new ClassPathResource(path).getInputStream()) {
            new XMLMapperBuilder(xml, configuration, path, configuration.getSqlFragments()).parse();
        }
        return template.getMapper(DataDatasetRowScopeMapper.class);
    }

    @Bean
    DataDatasetService datasets() {
        DataDatasetService service = mock(DataDatasetService.class);
        when(service.getById(TABLE_DATASET)).thenReturn(dataset(TABLE_DATASET, null));
        when(service.getById(SQL_DATASET)).thenReturn(dataset(SQL_DATASET, """
                SELECT d.title FROM dataset_orders d WHERE (d.kind = :first OR d.kind = :second) /*DATA_SCOPE*/
                """));
        when(service.getById(SQL_WITHOUT_SCOPE)).thenReturn(dataset(SQL_WITHOUT_SCOPE,
                "SELECT d.title FROM dataset_orders d"));
        return service;
    }

    private DataDataset dataset(long id, String sql) {
        DataDataset dataset = new DataDataset();
        dataset.setId(id);
        dataset.setTenantId(1L);
        dataset.setConnectionId(41L);
        dataset.setDatasetType(sql == null ? "TABLE" : "SQL");
        dataset.setTableName("dataset_orders");
        dataset.setSqlText(sql);
        dataset.setPublishStatus(1);
        dataset.setStatus(1);
        dataset.setCacheEnabled(1);
        return dataset;
    }

    @Bean
    DataConnectionService datasetConnections() {
        DataConnectionService service = mock(DataConnectionService.class);
        DataConnection connection = new DataConnection();
        connection.setId(41L);
        connection.setStatus(1);
        connection.setDbType("postgresql");
        when(service.getById(41L)).thenReturn(connection);
        return service;
    }

    @Bean
    DataDatasetFieldService datasetFields() {
        DataDatasetFieldService service = mock(DataDatasetFieldService.class);
        DataDatasetField title = new DataDatasetField();
        title.setFieldName("title");
        title.setDisplayEnabled(1);
        when(service.listByDatasetId(anyLong())).thenReturn(List.of(title));
        return service;
    }

    @Bean
    DatasetParamSchemaParser paramSchemaParser(ObjectMapper json) {
        return new DatasetParamSchemaParser(json);
    }

    @Bean
    DataDimensionMapper dimensions() {
        return mock(DataDimensionMapper.class);
    }

    @Bean
    DataDimensionItemMapper dimensionItems() {
        return mock(DataDimensionItemMapper.class);
    }

    @Bean
    DataDatasetAclMapper datasetAcl() {
        return mock(DataDatasetAclMapper.class);
    }

    @Bean
    DatasetBusinessDatabase datasetBusinessDatabase() {
        return new DatasetBusinessDatabase(new EmbeddedDatabaseBuilder().setType(EmbeddedDatabaseType.H2)
                .setName("dataset_rows_" + UUID.randomUUID() + ";DATABASE_TO_LOWER=TRUE")
                .addScript("classpath:field-permission/dataset-business.sql").build());
    }

    @Bean
    JdbcDataSourceProvider datasetJdbc(DatasetBusinessDatabase business) throws Exception {
        JdbcDataSourceProvider jdbc = mock(JdbcDataSourceProvider.class);
        when(jdbc.getConnection(any(DataConnection.class))).thenAnswer(call -> business.dataSource().getConnection());
        return jdbc;
    }

    @Bean
    ICacheService datasetCache() {
        ICacheService cache = mock(ICacheService.class);
        Map<String, String> results = new ConcurrentHashMap<>();
        when(cache.get(anyString(), eq(String.class))).thenAnswer(call -> results.get(call.getArgument(0)));
        doAnswer(call -> {
            results.put(call.getArgument(0), call.getArgument(1, String.class));
            return null;
        }).when(cache).set(anyString(), any(), anyLong(), any());
        return cache;
    }

    record DatasetBusinessDatabase(EmbeddedDatabase dataSource) implements AutoCloseable {
        @Override
        public void close() {
            dataSource.shutdown();
        }
    }
}
