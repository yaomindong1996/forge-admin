package com.mdframe.forge.admin.migration;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.h2.tools.RunScript;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DataScopeMigrationImpactSqlTest {

    private static final String SHARED_REGION = "V1.0.252__fix_list_sys_region_data_scope.sql";
    private static final String SAFE_MIGRATION = "V1.0.253__normalize_safe_legacy_role_defaults.sql";
    private static final String CUSTOM_ORGANIZATIONS = "V1.0.254__explicit_custom_role_data_scope.sql";
    private static final String TENANT_ADMIN = "V1.0.255__fix_tenant_admin_data_scope.sql";

    @ParameterizedTest
    @ValueSource(strings = {"MySQL", "PostgreSQL", "MSSQLServer"})
    void reportsOnlyChangedMemberOrgScopesUsingAReadOnlyAccount(String mode) throws Exception {
        String database = "jdbc:h2:mem:" + UUID.randomUUID();
        try (Connection owner = DriverManager.getConnection(database + ";MODE=" + mode, "sa", "")) {
            loadBase(owner, mode);
            loadFixture(owner, "migration-impact.sql");
            try (Connection reader = DriverManager.getConnection(database, "scope_preview_reader", "")) {
                assertThat(readImpacts(reader)).containsExactly(
                        new Impact(1, 22, 73, "DATASET", null, 3, "ORG", 16, 1, 3),
                        new Impact(1, 24, 73, "DATASET", null, 3, "ORG", 16, 2, 3),
                        new Impact(1, 22, 74, "DATASET", null, 5, "SELF", 16, 1, 3),
                        new Impact(1, 22, 73, "PAGE_MODULE", "ai:business:purchase_record", 5, "SELF", 16, 2, 3),
                        new Impact(1, 24, 73, "PAGE_MODULE", "ai:business:purchase_record", 3, "ORG", 16, 1, 3),
                        new Impact(1, 22, 74, "PAGE_MODULE", "ai:business:purchase_record", 5, "CUSTOM", 16, 1, 3),
                        new Impact(2, 22, 75, "DATASET", null, 4, "ORG_AND_CHILD", 28, 1, 1),
                        new Impact(2, 22, 75, "PAGE_MODULE", "system:department", 4, "ORG_AND_CHILD", 28, 1, 1));
                try (var statement = reader.createStatement()) {
                    assertThatThrownBy(() -> statement.executeUpdate("UPDATE sys_role SET data_scope = 2 WHERE id = 16"))
                            .isInstanceOf(SQLException.class);
                }
            }
        }
    }

    @ParameterizedTest
    @CsvSource({"MySQL,mysql", "PostgreSQL,postgresql", "MSSQLServer,sqlserver"})
    void flywayUpgradesOnlySafeDefaultsAndPreservesTheImpactReport(String mode, String dialect,
                                                                @TempDir Path migrations) throws Exception {
        copyMigrations(dialect, migrations, SHARED_REGION, SAFE_MIGRATION);
        String database = "jdbc:h2:mem:" + UUID.randomUUID();
        try (Connection owner = DriverManager.getConnection(database + ";MODE=" + mode, "sa", "")) {
            loadBase(owner, mode);
            loadFixture(owner, "migration-impact.sql");
            loadFixture(owner, "safe-role-defaults.sql");
            assertThat(flyway(database, migrations).target("1.0.252").load().migrate().migrationsExecuted).isEqualTo(1);

            Map<Long, Integer> expected = roleDefaults(owner);
            for (long roleId : new long[]{31L, 32L, 33L, 39L}) {
                assertThat(expected.put(roleId, 2)).isEqualTo(6);
            }
            try (Connection reader = DriverManager.getConnection(database, "scope_preview_reader", "")) {
                List<Impact> original = readImpacts(reader);
                assertThat(original).isNotEmpty();
                Flyway upgrade = flyway(database, migrations).load();
                assertThat(upgrade.migrate().migrationsExecuted).isEqualTo(1);
                assertThat(upgrade.info().current().getVersion().getVersion()).isEqualTo("1.0.253");
                assertThat(roleDefaults(owner)).isEqualTo(expected);
                assertThat(readImpacts(reader)).isEqualTo(original);
                upgrade.validate();
                assertThat(upgrade.migrate().migrationsExecuted).isZero();
            }
            try (var statement = owner.createStatement()) {
                try (var rows = statement.executeQuery("SELECT data_scope FROM sys_role_module_data_scope WHERE id = 601")) {
                    assertThat(rows.next()).isTrue();
                    assertThat(rows.getInt(1)).isEqualTo(6);
                }
                assertThat(statement.executeUpdate(Files.readString(migrations.resolve(SAFE_MIGRATION)))).isZero();
            }
        }
    }

    @ParameterizedTest
    @CsvSource({"MySQL,mysql", "PostgreSQL,postgresql", "MSSQLServer,sqlserver"})
    void flywayKeepsAConfiguredBaselineWithoutLegacyDefaults(String mode, String dialect,
                                                              @TempDir Path migrations) throws Exception {
        copyMigrations(dialect, migrations, SHARED_REGION, SAFE_MIGRATION, CUSTOM_ORGANIZATIONS, TENANT_ADMIN);
        String database = "jdbc:h2:mem:" + UUID.randomUUID();
        try (Connection owner = DriverManager.getConnection(database + ";MODE=" + mode, "sa", "")) {
            loadBase(owner, mode);
            try (var statement = owner.createStatement()) {
                statement.execute("CREATE TABLE sys_user_role (tenant_id BIGINT, user_id BIGINT, role_id BIGINT)");
            }
            Map<Long, Integer> baseline = roleDefaults(owner);
            Flyway upgrade = flyway(database, migrations).load();
            assertThat(upgrade.migrate().migrationsExecuted).isEqualTo(4);
            assertThat(roleDefaults(owner)).isEqualTo(baseline);
            upgrade.validate();
            assertThat(upgrade.migrate().migrationsExecuted).isZero();
        }
    }

    @ParameterizedTest
    @CsvSource({"MySQL,mysql", "PostgreSQL,postgresql", "MSSQLServer,sqlserver"})
    void upgradesFromMainPreservingSharedRegionAndRoleRepairs(
            String mode, String dialect, @TempDir Path migrations) throws Exception {
        copyMigrations(dialect, migrations, SHARED_REGION, SAFE_MIGRATION, CUSTOM_ORGANIZATIONS, TENANT_ADMIN);
        String database = "jdbc:h2:mem:" + UUID.randomUUID();
        try (Connection owner = DriverManager.getConnection(database + ";MODE=" + mode, "sa", "")) {
            loadBase(owner, mode);
            loadFixture(owner, "migration-impact.sql");
            loadFixture(owner, "merged-scope-migrations.sql");
            Flyway upstream = flyway(database, migrations).target("1.0.252").load();
            assertThat(upstream.migrate().migrationsExecuted).isOne();
            assertThat(upstream.info().current().getScript()).isEqualTo(SHARED_REGION);
            assertSharedRegionConfig(owner);
            assertThat(roleDefaults(owner)).containsEntry(71L, 1);

            try (var statement = owner.createStatement()) {
                statement.executeUpdate("""
                        INSERT INTO sys_role_module_data_scope (id, tenant_id, role_id, module_code, data_scope)
                        VALUES (701, 1, 17, 'legacy:custom', 5), (702, 2, 17, 'foreign:custom', 5)
                        """);
            }
            Flyway upgrade = flyway(database, migrations).load();
            assertThat(upgrade.migrate().migrationsExecuted).isEqualTo(3);
            assertThat(upgrade.info().current().getScript()).isEqualTo(TENANT_ADMIN);
            assertThat(roleDefaults(owner)).containsEntry(17L, 8).containsEntry(18L, 7)
                    .containsEntry(71L, 2).containsEntry(72L, 1).containsEntry(73L, 1).containsEntry(74L, 1);
            assertSharedRegionConfig(owner);
            assertThat(integers(owner, "SELECT data_scope FROM sys_role_module_data_scope WHERE id IN (701, 702) ORDER BY id"))
                    .containsExactly(8, 5);
            assertThat(integers(owner, "SELECT explicit_selection FROM sys_role_data_scope ORDER BY id")).containsExactly(0, 0);
            assertThat(integers(owner, "SELECT tenant_id FROM sys_dict_data WHERE dict_type = 'sys_role_data_scope' AND dict_value = '8'"))
                    .containsExactly(1);
            upgrade.validate();
            assertThat(upgrade.migrate().migrationsExecuted).isZero();
        }
    }

    private void assertSharedRegionConfig(Connection connection) throws SQLException {
        try (var statement = connection.createStatement(); var rows = statement.executeQuery("""
                SELECT tenant_id_column, user_id_column, org_id_column, region_code_column, user_region_column
                FROM sys_data_scope_config WHERE id IN (91, 92) ORDER BY id
                """)) {
            assertThat(rows.next()).isTrue();
            assertThat(List.of(rows.getString(1), rows.getString(2), rows.getString(3), rows.getString(4), rows.getString(5)))
                    .containsExactly("", "", "", "code", "code");
            assertThat(rows.next()).isTrue();
            assertThat(rows.getString(1)).isEqualTo("tenant_id");
        }
    }

    private List<Integer> integers(Connection connection, String sql) throws SQLException {
        List<Integer> values = new ArrayList<>();
        try (var statement = connection.createStatement(); var rows = statement.executeQuery(sql)) {
            while (rows.next()) {
                values.add(rows.getInt(1));
            }
        }
        return values;
    }

    private void copyMigrations(String dialect, Path target, String... scripts) throws Exception {
        Path source = Path.of(System.getProperty("basedir", ".")).resolve("../db/" + dialect + "/migration");
        for (String script : scripts) {
            Files.copy(source.resolve(script), target.resolve(script));
        }
    }

    private FluentConfiguration flyway(String database, Path migrations) {
        return Flyway.configure().dataSource(database, "sa", "").locations("filesystem:" + migrations)
                .table("forge_schema_history").baselineOnMigrate(true).baselineVersion("1.0.251");
    }

    private Map<Long, Integer> roleDefaults(Connection owner) throws SQLException {
        Map<Long, Integer> defaults = new LinkedHashMap<>();
        try (var statement = owner.createStatement(); var rows = statement.executeQuery("SELECT id, data_scope FROM sys_role")) {
            while (rows.next()) {
                defaults.put(rows.getLong("id"), rows.getObject("data_scope", Integer.class));
            }
        }
        return defaults;
    }

    private void loadFixture(Connection connection, String file) throws Exception {
        try (var source = getClass().getResourceAsStream("/field-permission/" + file);
             var input = new InputStreamReader(source, StandardCharsets.UTF_8)) {
            RunScript.execute(connection, input);
        }
    }

    private void loadBase(Connection connection, String mode) throws Exception {
        loadFixture(connection, "schema.sql");
        loadFixture(connection, "preview-fixture.sql");
        if ("MSSQLServer".equals(mode)) {
            try (var statement = connection.createStatement()) {
                statement.execute("""
                        CREATE ALIAS SYSUTCDATETIME AS $$
                        java.sql.Timestamp timestamp() {
                            return java.sql.Timestamp.from(java.time.Instant.now());
                        }
                        $$
                        """);
            }
        }
    }

    private List<Impact> readImpacts(Connection reader) throws Exception {
        Path scripts = Path.of(System.getProperty("basedir", ".")).resolve("../scripts/db");
        String sql = Files.readString(scripts.resolve("preview-role-data-scope-migration.sql"));
        List<Impact> impacts = new ArrayList<>();
        try (var statement = reader.createStatement(); var rows = statement.executeQuery(sql)) {
            while (rows.next()) {
                assertThat(rows.getInt("after_scope_code")).isEqualTo(2);
                assertThat(rows.getString("after_scope")).isEqualTo("TENANT_ALL");
                impacts.add(new Impact(rows.getLong("tenant_id"), rows.getLong("user_id"), rows.getLong("org_id"),
                        rows.getString("target_type"), rows.getString("module_code"), rows.getInt("before_scope_code"),
                        rows.getString("before_scope"), rows.getLong("example_legacy_role_id"),
                        rows.getInt("legacy_role_count"), rows.getInt("affected_context_count")));
            }
        }
        return impacts;
    }

    private record Impact(long tenantId, long userId, long orgId, String targetType, String moduleCode,
                          int beforeScopeCode, String beforeScope, long legacyRoleId,
                          int legacyRoleCount, int affectedContextCount) {
    }
}
