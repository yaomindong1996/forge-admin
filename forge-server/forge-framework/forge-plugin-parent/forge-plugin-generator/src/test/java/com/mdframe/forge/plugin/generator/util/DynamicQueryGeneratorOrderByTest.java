package com.mdframe.forge.plugin.generator.util;

import com.mdframe.forge.starter.core.exception.BusinessException;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DynamicQueryGeneratorOrderByTest {

    private Map<String, String> mapping() {
        Map<String, String> mapping = new LinkedHashMap<>();
        mapping.put("id", "id");
        mapping.put("customerName", "customer_name");
        mapping.put("customer_name", "customer_name");
        mapping.put("createTime", "create_time");
        return mapping;
    }

    @Test
    void shouldBuildOrderByForWhitelistedFields() {
        assertEquals("customer_name ASC", DynamicQueryGenerator.buildOrderByClause("customerName", "asc", mapping()));
        assertEquals("customer_name DESC", DynamicQueryGenerator.buildOrderByClause("customer_name", "DESC", mapping()));
        assertEquals("customer_name, create_time ASC",
                DynamicQueryGenerator.buildOrderByClause("customerName,createTime", "asc", mapping()));
    }

    @Test
    void blankOrderByShouldFallbackToPrimaryKey() {
        assertEquals("id DESC", DynamicQueryGenerator.buildOrderByClause(null, "asc", mapping()));
        assertEquals("id DESC", DynamicQueryGenerator.buildOrderByClause("  ", "asc", mapping()));
        assertEquals("customer_name DESC", DynamicQueryGenerator.buildOrderByClause("customerName", " ", mapping()));
    }

    @Test
    void shouldRejectUnknownOrExpressionOrderByFields() {
        assertThrows(BusinessException.class,
                () -> DynamicQueryGenerator.buildOrderByClause("unknownField", "asc", mapping()));
        assertThrows(BusinessException.class,
                () -> DynamicQueryGenerator.buildOrderByClause("if(1=1,sleep(3),0)", "asc", mapping()));
        assertThrows(BusinessException.class,
                () -> DynamicQueryGenerator.buildOrderByClause("id desc", "asc", mapping()));
        assertThrows(BusinessException.class,
                () -> DynamicQueryGenerator.buildOrderByClause("`id`", "asc", mapping()));
        assertThrows(BusinessException.class,
                () -> DynamicQueryGenerator.buildOrderByClause("customerName", "asc", Map.of()));
    }

    @Test
    void shouldRejectNonEnumDirection() {
        assertThrows(BusinessException.class,
                () -> DynamicQueryGenerator.buildOrderByClause("customerName", "asc; drop table x", mapping()));
        assertThrows(BusinessException.class,
                () -> DynamicQueryGenerator.buildOrderByClause("customerName", "sideways", mapping()));
    }
}
