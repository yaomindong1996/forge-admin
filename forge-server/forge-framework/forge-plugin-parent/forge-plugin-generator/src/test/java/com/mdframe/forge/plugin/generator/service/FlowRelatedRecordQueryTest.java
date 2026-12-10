package com.mdframe.forge.plugin.generator.service;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FlowRelatedRecordQueryTest {

    @Test
    void businessIdLookupUsesLimitOnMysqlAndOffsetFetchOnSqlServer() {
        String mysql = FlowRelatedRecordQuery.businessIdsSql(false);
        assertTrue(mysql.contains("LIMIT :limit"), mysql);
        assertFalse(mysql.contains("FETCH"), mysql);
        assertFalse(mysql.contains("ORDER BY"), mysql);

        String sqlServer = FlowRelatedRecordQuery.businessIdsSql(true);
        assertTrue(sqlServer.contains("ORDER BY business_id"), sqlServer);
        assertTrue(sqlServer.contains("OFFSET 0 ROWS FETCH NEXT :limit ROWS ONLY"), sqlServer);
        assertFalse(sqlServer.contains("LIMIT"), sqlServer);
    }

    @Test
    void listBusinessIdsKeepsMysqlLimitWhenPlatformCannotBeDetected() {
        NamedParameterJdbcTemplate jdbc = mock(NamedParameterJdbcTemplate.class);
        when(jdbc.queryForList(anyString(), any(SqlParameterSource.class), eq(String.class)))
                .thenReturn(List.of("88"));
        FlowRelatedRecordQuery query = new FlowRelatedRecordQuery(jdbc);

        assertEquals(List.of("88"), query.listBusinessIds(1L, 9L, "ORDER"));

        verify(jdbc).queryForList(eq(FlowRelatedRecordQuery.businessIdsSql(false)),
                any(SqlParameterSource.class), eq(String.class));
    }
}
