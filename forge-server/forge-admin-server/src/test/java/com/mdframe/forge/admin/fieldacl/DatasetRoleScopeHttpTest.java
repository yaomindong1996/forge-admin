package com.mdframe.forge.admin.fieldacl;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.context.SaTokenContext;
import cn.dev33.satoken.context.SaTokenContextForThreadLocal;
import cn.dev33.satoken.dao.SaTokenDao;
import cn.dev33.satoken.dao.SaTokenDaoDefaultImpl;
import cn.dev33.satoken.stp.StpInterface;
import cn.dev33.satoken.stp.StpUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mdframe.forge.starter.auth.config.StpInterfaceImpl;
import com.mdframe.forge.starter.datascope.config.DataScopeProperties;
import com.mdframe.forge.starter.datascope.config.DataScopeProperties.RoleMergeMode;
import com.mdframe.forge.starter.datascope.service.impl.DataScopeServiceImpl;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.test.annotation.DirtiesContext;

import javax.sql.DataSource;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.mdframe.forge.admin.fieldacl.DatasetRoleScopeFixture.SQL_DATASET;
import static com.mdframe.forge.admin.fieldacl.DatasetRoleScopeFixture.SQL_WITHOUT_SCOPE;
import static com.mdframe.forge.admin.fieldacl.DatasetRoleScopeFixture.TABLE_DATASET;
import static com.mdframe.forge.admin.fieldacl.RoleFieldPermissionFixture.FIXTURE_SESSION;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = DatasetRoleScopeFixture.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"spring.config.name=field-permission-test", "forge.test.role-preview=true",
                "forge.datascope.role-merge-mode=BY_DIMENSION"})
@DirtiesContext
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DatasetRoleScopeHttpTest {
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    @LocalServerPort
    private int port;
    @Autowired
    private DataSource platform;
    @Autowired
    private DatasetRoleScopeFixture.DatasetBusinessDatabase business;
    @Autowired
    private ObjectMapper json;
    @Autowired
    private DataScopeProperties properties;
    @Autowired
    private DataScopeServiceImpl dataScopes;
    private SaTokenContext previousContext;
    private SaTokenDao previousDao;
    private StpInterface previousPermissions;

    @BeforeAll
    void prepareDataset() {
        new ResourceDatabasePopulator(new ClassPathResource("field-permission/dataset-platform.sql")).execute(platform);
        previousContext = SaManager.getSaTokenContext();
        previousDao = SaManager.getSaTokenDao();
        previousPermissions = SaManager.getStpInterface();
        SaManager.setSaTokenContext(new SaTokenContextForThreadLocal());
        SaManager.setSaTokenDao(new SaTokenDaoDefaultImpl());
        SaManager.setStpInterface(new StpInterfaceImpl());
    }

    @AfterAll
    void restoreSessionSetup() {
        SaManager.setStpInterface(previousPermissions);
        SaManager.setSaTokenDao(previousDao);
        SaManager.setSaTokenContext(previousContext);
    }

    @Test
    void appliesTheSameCombinedScopeToTableAndSqlDatasets() throws Exception {
        assertThat(properties.getRoleMergeMode()).isEqualTo(RoleMergeMode.BY_DIMENSION);
        String member = login();
        assertThat(titles(query(member, TABLE_DATASET))).containsExactlyInAnyOrder("OWN-ROOT", "ORG-DESCENDANT", "ORG-CHILD");
        assertThat(titles(query(member, SQL_DATASET))).containsExactlyInAnyOrder("OWN-ROOT", "ORG-DESCENDANT", "ORG-CHILD");
        assertThat(query(member, SQL_WITHOUT_SCOPE).path("message").asText()).contains("/*DATA_SCOPE*/");
    }

    @Test
    void recalculatesTheScopeBeforeReadingCachedRows() throws Exception {
        String member = login();
        JdbcTemplate metadata = new JdbcTemplate(platform);
        JdbcTemplate source = new JdbcTemplate(business.dataSource());
        assertThat(titles(query(member, TABLE_DATASET))).hasSize(3);
        try {
            source.update("UPDATE dataset_orders SET title = ? WHERE id = ?", "OWN-ROOT-UPDATED", 1L);
            assertThat(titles(query(member, TABLE_DATASET))).contains("OWN-ROOT");

            updateRegionStrategy(metadata, "SELF_AND_CHILDREN");
            assertThat(titles(query(member, TABLE_DATASET))).containsExactlyInAnyOrder("OWN-ROOT-UPDATED", "ORG-CHILD");
            updateRegionStrategy(metadata, "SELF");
            assertThat(titles(query(member, TABLE_DATASET))).containsExactly("OWN-ROOT-UPDATED");

            metadata.update("UPDATE ai_report_data_dataset_row_scope SET tenant_column = NULL WHERE dataset_id = ?", TABLE_DATASET);
            JsonNode missingTenantColumn = query(member, TABLE_DATASET);
            assertThat(missingTenantColumn.path("code").asInt()).isNotEqualTo(200);
            assertThat(missingTenantColumn.path("message").asText()).contains("租户字段");
        } finally {
            updateRegionStrategy(metadata, "SELF_AND_DESCENDANTS");
            metadata.update("UPDATE ai_report_data_dataset_row_scope SET tenant_column = ? WHERE dataset_id = ?",
                    "tenant_id", TABLE_DATASET);
            source.update("UPDATE dataset_orders SET title = ? WHERE id = ?", "OWN-ROOT", 1L);
        }
    }

    @Test
    void usesNarrowerRoleGrantsAfterTheSnapshotRefresh() throws Exception {
        String member = login();
        JdbcTemplate metadata = new JdbcTemplate(platform);
        assertThat(titles(query(member, TABLE_DATASET))).hasSize(3);
        try {
            metadata.update("UPDATE sys_role SET data_scope = 5 WHERE tenant_id = 1 AND id IN (11, 12)");
            dataScopes.reloadLocalDataScopeCache();
            assertThat(titles(query(member, TABLE_DATASET))).containsExactly("OWN-ROOT");
        } finally {
            metadata.update("UPDATE sys_role SET data_scope = 3 WHERE tenant_id = 1 AND id IN (11, 12)");
            dataScopes.reloadLocalDataScopeCache();
        }
    }

    @Test
    void customOrganizationRespectsBothMergeModesAndRequiresExplicitConfirmationInCompatibilityMode() throws Exception {
        String member = login();
        JdbcTemplate metadata = new JdbcTemplate(platform);
        var originalMode = properties.getRoleMergeMode();
        properties.setRoleMergeMode(RoleMergeMode.LEGACY_PRIORITY);
        try {
            metadata.update("UPDATE sys_role SET data_scope = 8 WHERE tenant_id = 1 AND id = 11");
            metadata.update("UPDATE sys_role SET data_scope = 5 WHERE tenant_id = 1 AND id = 12");
            assertThat(titles(query(member, TABLE_DATASET))).isEmpty();
            metadata.update("INSERT INTO sys_role_data_scope (tenant_id, role_id, org_id) VALUES (1, 11, 73)");
            assertThat(titles(query(member, TABLE_DATASET))).contains("OWN-ROOT").doesNotContain("ORG-CHILD");

            metadata.update("UPDATE sys_role_data_scope SET explicit_selection = 1 WHERE tenant_id = 1 AND role_id = 11");
            assertThat(titles(query(member, TABLE_DATASET))).containsExactlyInAnyOrder("ORG-CHILD", "ORG-DESCENDANT");
            assertThat(titles(query(member, SQL_DATASET))).containsExactlyInAnyOrder("ORG-CHILD", "ORG-DESCENDANT");

            properties.setRoleMergeMode(RoleMergeMode.BY_DIMENSION);
            dataScopes.reloadLocalDataScopeCache();
            assertThat(titles(query(member, TABLE_DATASET))).containsExactlyInAnyOrder("OWN-ROOT", "ORG-CHILD", "ORG-DESCENDANT");
        } finally {
            metadata.update("DELETE FROM sys_role_data_scope WHERE tenant_id = 1 AND role_id = 11");
            metadata.update("UPDATE sys_role SET data_scope = 3 WHERE tenant_id = 1 AND id IN (11, 12)");
            properties.setRoleMergeMode(originalMode);
            dataScopes.reloadLocalDataScopeCache();
        }
    }

    private void updateRegionStrategy(JdbcTemplate jdbc, String strategy) {
        jdbc.update("UPDATE ai_report_data_dataset_row_scope SET region_strategy = ? WHERE dataset_id = ?",
                strategy, TABLE_DATASET);
    }

    private List<String> titles(JsonNode response) {
        assertThat(response.path("code").asInt()).as("%s", response).isEqualTo(200);
        List<String> titles = new ArrayList<>();
        response.at("/data/source").forEach(row -> titles.add(row.path("title").asText()));
        return titles;
    }

    private String login() throws Exception {
        HttpRequest request = HttpRequest.newBuilder(uri(FIXTURE_SESSION + "?actor=BOTH_ROLES"))
                .POST(HttpRequest.BodyPublishers.noBody()).build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).isEqualTo(200);
        return response.body();
    }

    private JsonNode query(String token, long datasetId) throws Exception {
        Map<String, Object> body = Map.of("datasetId", datasetId, "params", Map.of("first", "primary", "second", "secondary"));
        HttpRequest request = HttpRequest.newBuilder(uri("/data/dataset/runtime/query"))
                .header(StpUtil.getTokenName(), token)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)))
                .timeout(Duration.ofSeconds(10)).build();
        return json.readTree(http.send(request, HttpResponse.BodyHandlers.ofString()).body());
    }

    private URI uri(String path) {
        return URI.create("http://127.0.0.1:" + port + path);
    }
}
