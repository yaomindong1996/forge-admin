package com.mdframe.forge.starter.datascope.handler;

import com.mdframe.forge.starter.datascope.config.DataScopeProperties;
import com.mdframe.forge.starter.datascope.context.DataScopeContext;
import com.mdframe.forge.starter.datascope.entity.SysDataScopeConfig;
import com.mdframe.forge.starter.datascope.enums.DataScopeType;
import com.mdframe.forge.starter.datascope.model.DataScopeComposition;
import com.mdframe.forge.starter.datascope.service.IDataScopeService;
import net.sf.jsqlparser.expression.operators.conditional.AndExpression;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.statement.select.Select;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DataScopeFlowRelatedVisibilityTest {

    @Test
    void shouldOrFlowRelatedRecordsOnSelfScope() throws Exception {
        String where = rewriteSelfScope(1, "sample_purchase_order");
        assertTrue(where.contains("t.create_by = 9"));
        assertTrue(where.contains("sys_flow_record_participant"));
        assertTrue(where.contains("sample_purchase_order"));
        assertTrue(where.contains("t.id"));
        assertTrue(where.toUpperCase().contains("CONCAT"));
        assertFalse(where.toLowerCase().contains("varchar"));
    }

    @Test
    void shouldSkipFlowRelatedWhenNotEnabled() throws Exception {
        String where = rewriteSelfScope(0, "sample_purchase_order");
        assertTrue(where.contains("t.create_by = 9"));
        assertFalse(where.contains("sys_flow_record_participant"));
    }

    @Test
    void shouldResolveBusinessTypeFromLowcodeResourceCode() throws Exception {
        SysDataScopeConfig config = baseConfig(1, null);
        config.setResourceCode("ai:business:ORDER");
        String where = rewrite(config);
        assertTrue(where.contains("ORDER"));
        assertTrue(where.contains("sys_flow_record_participant"));
    }

    @Test
    void combinedScopeKeepsRegionOutsideTheWorkflowGrant() {
        IDataScopeService service = mock(IDataScopeService.class);
        when(service.getRegionAndChildCodes("150000")).thenReturn(Set.of("150000", "150101"));
        DataScopeContext context = new DataScopeContext();
        context.setUserId(9L);
        context.setTenantId(1L);
        context.setRegionCode("150000");
        context.setRegionLevel(1);
        context.setComposition(DataScopeComposition.from(Set.of(DataScopeType.SELF, DataScopeType.REGION)));
        SysDataScopeConfig config = baseConfig(1, "sample_purchase_order");
        config.setRegionCodeColumn("region_code");
        DataScopeSqlConditions conditions = new DataScopeSqlConditions(service);

        AndExpression condition = assertInstanceOf(AndExpression.class, conditions.build(config, context, DataScopeType.COMBINED));
        assertTrue(condition.getLeftExpression().toString().contains("sys_flow_record_participant"));
        assertTrue(condition.getRightExpression().toString().contains("t.region_code IN"));
        assertTrue(condition.getRightExpression().toString().contains("150101"));

        config.setRegionCodeColumn(null);
        AndExpression unavailable = assertInstanceOf(AndExpression.class, conditions.build(config, context, DataScopeType.COMBINED));
        assertEquals("(1 = 0)", unavailable.getRightExpression().toString());
    }

    private String rewriteSelfScope(int flowRelatedVisible, String businessType) throws Exception {
        SysDataScopeConfig config = baseConfig(flowRelatedVisible, businessType);
        return rewrite(config);
    }

    private SysDataScopeConfig baseConfig(int flowRelatedVisible, String businessType) {
        SysDataScopeConfig config = new SysDataScopeConfig();
        config.setTableAlias("t");
        config.setUserIdColumn("create_by");
        config.setFlowRelatedVisible(flowRelatedVisible);
        config.setFlowBusinessType(businessType);
        config.setRecordIdColumn("id");
        return config;
    }

    private String rewrite(SysDataScopeConfig config) throws Exception {
        DataScopeInterceptor interceptor = new DataScopeInterceptor(
                mock(com.mdframe.forge.starter.datascope.service.IDataScopeService.class),
                new DataScopeProperties());
        DataScopeContext context = new DataScopeContext();
        context.setUserId(9L);
        context.setTenantId(1L);
        Method method = DataScopeInterceptor.class.getDeclaredMethod("buildDataScopeSql",
                String.class, SysDataScopeConfig.class, DataScopeContext.class, DataScopeType.class);
        method.setAccessible(true);
        String modifiedSql = (String) method.invoke(interceptor, """
                SELECT t.id FROM biz_sample_purchase_order t WHERE t.del_flag = 0
                """, config, context, DataScopeType.SELF);
        return ((Select) CCJSqlParserUtil.parse(modifiedSql)).getPlainSelect().getWhere().toString();
    }
}
