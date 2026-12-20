package com.mdframe.forge.plugin.system.mapper;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SysRoleMapperXmlContractTest {

    @Test
    void shouldPrioritizeRolesAlreadyAssignedToTheRequestedUserAndOrg() throws IOException {
        String xml = Files.readString(Path.of("src/main/resources/mapper/SysRoleMapper.xml"));

        assertTrue(xml.contains("query.prioritizedUserId != null and query.orgId != null"));
        assertTrue(xml.contains("prioritized_uor.user_id = #{query.prioritizedUserId}"));
        assertTrue(xml.contains("prioritized_uor.org_id = #{query.orgId}"));
        assertTrue(xml.contains("prioritized_uor.role_id = r.id"));
    }

    @Test
    void shouldCheckBothDirectAndOrganizationBoundUsersInTheRoleTenant() throws Exception {
        JdbcDataSource dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:role_scope_" + UUID.randomUUID() + ";MODE=MySQL");
        Configuration configuration = new Configuration(
                new Environment("role-scope", new JdbcTransactionFactory(), dataSource));
        String path = "src/main/resources/mapper/SysRoleMapper.xml";
        try (var xml = Files.newInputStream(Path.of(path))) {
            new XMLMapperBuilder(xml, configuration, path, configuration.getSqlFragments()).parse();
        }

        try (var session = new SqlSessionFactoryBuilder().build(configuration).openSession(true);
             var statement = session.getConnection().createStatement()) {
            statement.execute("CREATE TABLE sys_user (id BIGINT PRIMARY KEY, user_type INTEGER)");
            statement.execute("CREATE TABLE sys_user_tenant (user_id BIGINT, tenant_id BIGINT, member_type INTEGER, status INTEGER)");
            statement.execute("CREATE TABLE sys_user_role (user_id BIGINT, tenant_id BIGINT, role_id BIGINT)");
            statement.execute("CREATE TABLE sys_user_org_role (user_id BIGINT, tenant_id BIGINT, role_id BIGINT)");
            statement.execute("INSERT INTO sys_user VALUES (1, 0), (2, 1), (3, 2), (4, 2)");
            statement.execute("INSERT INTO sys_user_tenant VALUES (2, 9, 1, 1), (3, 9, 2, 1), (4, 10, 2, 1)");
            statement.execute("INSERT INTO sys_user_role VALUES (1, 9, 30), (2, 9, 30)");
            statement.execute("INSERT INTO sys_user_org_role VALUES (2, 9, 30), (3, 9, 30), (4, 10, 30)");

            String countUsers = SysRoleMapper.class.getName() + ".countRoleUsersExceedingDataScope";
            assertEquals(1L, session.<Long>selectOne(countUsers,
                    Map.of("dataScope", 2, "roleId", 30L, "tenantId", 9L)));
            assertEquals(2L, session.<Long>selectOne(countUsers,
                    Map.of("dataScope", 1, "roleId", 30L, "tenantId", 9L)));
        }
    }
}
