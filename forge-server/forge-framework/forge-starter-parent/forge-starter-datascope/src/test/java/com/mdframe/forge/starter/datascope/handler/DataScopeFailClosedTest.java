package com.mdframe.forge.starter.datascope.handler;

import com.mdframe.forge.starter.datascope.config.DataScopeProperties;
import com.mdframe.forge.starter.datascope.context.DataScopeContext;
import com.mdframe.forge.starter.datascope.entity.SysDataScopeConfig;
import com.mdframe.forge.starter.datascope.enums.DataScopeType;
import com.mdframe.forge.starter.datascope.service.IDataScopeService;
import org.apache.ibatis.executor.Executor;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.mapping.SqlCommandType;
import org.apache.ibatis.mapping.SqlSource;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.ResultHandler;
import org.apache.ibatis.session.RowBounds;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DataScopeFailClosedTest {

    @Test
    void shouldAllowExplicitlyDisabledRuleEvenInStrictPolicy() {
        IDataScopeService service = mock(IDataScopeService.class);
        SysDataScopeConfig config = new SysDataScopeConfig();
        config.setEnabled(0);
        when(service.getDataScopeConfig("com.example.UserMapper.selectPage")).thenReturn(config);
        DataScopeProperties properties = new DataScopeProperties();
        properties.setUnconfiguredPolicy(DataScopeProperties.UnconfiguredPolicy.DENY);
        QueryFixture fixture = queryFixture("com.example.UserMapper.selectPage");
        assertDoesNotThrow(() -> fixture.invoke(new DataScopeInterceptor(service, properties)));
    }

    @Test
    void shouldDenyUnconfiguredMapperInStrictPolicy() {
        IDataScopeService service = mock(IDataScopeService.class);
        DataScopeProperties properties = new DataScopeProperties();
        properties.setUnconfiguredPolicy(DataScopeProperties.UnconfiguredPolicy.DENY);
        DataScopeInterceptor interceptor = new DataScopeInterceptor(service, properties);
        QueryFixture fixture = queryFixture("com.example.UserMapper.selectPage");

        assertThrows(SQLException.class, () -> fixture.invoke(interceptor));
    }

    @Test
    void shouldWarnAndAllowUnconfiguredMapperInCompatibilityPolicy() {
        IDataScopeService service = mock(IDataScopeService.class);
        DataScopeProperties properties = new DataScopeProperties();
        properties.setUnconfiguredPolicy(DataScopeProperties.UnconfiguredPolicy.WARN);
        DataScopeInterceptor interceptor = new DataScopeInterceptor(service, properties);
        QueryFixture fixture = queryFixture("com.example.UserMapper.selectPage");

        assertDoesNotThrow(() -> fixture.invoke(interceptor));
    }

    @Test
    void shouldFailClosedWhenConfiguredMapperCannotLoadUserContext() {
        IDataScopeService service = mock(IDataScopeService.class);
        SysDataScopeConfig config = new SysDataScopeConfig();
        config.setEnabled(1);
        when(service.getDataScopeConfig("com.example.UserMapper.selectPage")).thenReturn(config);
        when(service.getCurrentUserDataScope()).thenThrow(new IllegalStateException("missing context"));
        DataScopeInterceptor interceptor = new DataScopeInterceptor(service, new DataScopeProperties());
        QueryFixture fixture = queryFixture("com.example.UserMapper.selectPage");

        assertThrows(SQLException.class, () -> fixture.invoke(interceptor));
    }

    @Test
    void shouldRestrictPersonalScopeToItsOwnerAndDenyQueryWhenOwnerColumnIsMissing() throws SQLException {
        IDataScopeService service = mock(IDataScopeService.class);
        String mapperId = "com.example.OrderMapper.selectVisible";
        SysDataScopeConfig config = new SysDataScopeConfig();
        config.setEnabled(1);
        config.setResourceCode("business:orders");
        config.setUserIdColumn("create_by");
        DataScopeContext context = new DataScopeContext();
        context.setUserId(70L);
        context.setTenantId(9L);
        context.setMinDataScope(DataScopeType.ROLE_SELF_CODE);
        when(service.getDataScopeConfig(mapperId)).thenReturn(config);
        when(service.getCurrentUserDataScope("business:orders")).thenReturn(context);
        DataScopeInterceptor interceptor = new DataScopeInterceptor(service, new DataScopeProperties());

        QueryFixture configured = queryFixture(mapperId);
        configured.invoke(interceptor);
        assertTrue(configured.boundSql().getSql().contains("create_by = 70"));

        config.setUserIdColumn(" ");
        QueryFixture missingColumn = queryFixture(mapperId + "_mpCount",
                "SELECT id FROM sys_user WHERE status = 1 OR status = 2");
        missingColumn.invoke(interceptor);
        assertTrue(missingColumn.boundSql().getSql().contains("(status = 1 OR status = 2) AND (1 = 0)"));
    }

    private QueryFixture queryFixture(String mapperId) {
        return queryFixture(mapperId, "SELECT id FROM sys_user");
    }

    private QueryFixture queryFixture(String mapperId, String sql) {
        Configuration configuration = new Configuration();
        SqlSource sqlSource = parameterObject -> new BoundSql(configuration,
                sql, List.of(), parameterObject);
        MappedStatement statement = new MappedStatement.Builder(configuration, mapperId, sqlSource,
                SqlCommandType.SELECT).build();
        return new QueryFixture(statement, statement.getBoundSql(null));
    }

    private record QueryFixture(MappedStatement statement, BoundSql boundSql) {

        void invoke(DataScopeInterceptor interceptor) throws SQLException {
            interceptor.beforeQuery(mock(Executor.class), statement, null, RowBounds.DEFAULT,
                    mock(ResultHandler.class), boundSql);
        }
    }
}
