package com.mdframe.forge.admin.tenant;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.context.SaTokenContext;
import cn.dev33.satoken.context.SaTokenContextForThreadLocal;
import cn.dev33.satoken.dao.SaTokenDao;
import cn.dev33.satoken.dao.SaTokenDaoDefaultImpl;
import cn.dev33.satoken.stp.StpUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mdframe.forge.starter.auth.util.PasswordUtil;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;

import javax.sql.DataSource;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import static com.mdframe.forge.admin.tenant.TenantLifecycleFixture.SESSION_PATH;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = TenantLifecycleFixture.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.config.name=tenant-lifecycle-test")
@DirtiesContext
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class TenantLifecycleHttpTest {

    private static final String PASSWORD = "TenantFixture9";
    private static final String PLATFORM_USER = "platform-fixture";
    private static final String DICT = "/system/dict/data/type/";
    private static final String TENANT = "/system/tenant";
    private static final String USER = "/system/user";
    private static final String ORG = "/system/org";
    private static final String CURRENT = "/test/tenant-lifecycle/user";

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    @LocalServerPort
    private int port;
    @Autowired
    private ObjectMapper json;
    @Autowired
    private DataSource dataSource;
    private JdbcTemplate jdbc;
    private SaTokenContext priorContext;
    private SaTokenDao priorDao;

    @BeforeAll
    void setup() {
        priorContext = SaManager.getSaTokenContext();
        priorDao = SaManager.getSaTokenDao();
        SaManager.setSaTokenContext(new SaTokenContextForThreadLocal());
        SaManager.setSaTokenDao(new SaTokenDaoDefaultImpl());
        jdbc = new JdbcTemplate(dataSource);
        jdbc.update("INSERT INTO sys_user (id, tenant_id, username, user_type, password) VALUES (1, 1, ?, 0, ?)",
                PLATFORM_USER, PasswordUtil.encrypt(PASSWORD));
        jdbc.update("INSERT INTO sys_org (id, tenant_id, org_name, ancestors) VALUES (1, 1, '默认公司', '0')");
    }

    @AfterAll
    void restoreSessions() {
        SaManager.setSaTokenDao(priorDao);
        SaManager.setSaTokenContext(priorContext);
    }

    @Test
    void opensTenantAndEditsOneOrganizationWithoutChangingOtherAuthorizations() throws Exception {
        String platform = login(PLATFORM_USER, 1);
        long tenant = createTenant(platform, "租户开通回归", "");
        long mainOrg = id("sys_org", "org_name", "租户开通回归", tenant);
        long adminRole = id("sys_role", "role_key", "tenant_admin", tenant);
        assertThat(jdbc.queryForList("SELECT resource_id FROM sys_role_resource WHERE tenant_id = ?", Long.class, tenant))
                .containsExactlyInAnyOrder(10L, 11L, 12L, 13L);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM sys_tenant_package_grant WHERE tenant_id = ?",
                Integer.class, tenant)).isEqualTo(1);
        assertPackageDataCopied(tenant);
        assertThat(switchTenant(platform, tenant).path("tenantId").asLong()).isEqualTo(tenant);

        long administrator = createUser(platform, tenant, "tenant-fixture-admin", 1, mainOrg);
        bindOrgRoles(platform, tenant, administrator, mainOrg, adminRole);
        String tenantAdmin = login("tenant-fixture-admin", tenant);
        assertThat(ok("GET", CURRENT, tenantAdmin, null).path("forcePasswordChange").asBoolean()).isTrue();
        // 当前用例从初次改密后的工作区继续，口令策略单独由登录模块测试覆盖。
        jdbc.update("UPDATE sys_user SET force_password_change = FALSE WHERE id = ?", administrator);
        tenantAdmin = login("tenant-fixture-admin", tenant);
        assertThat(ok("GET", "/test/tenant-lifecycle/menus", tenantAdmin, null).toString())
                .contains("用户管理").doesNotContain("租户管理");
        assertThat(ok("GET", USER + "/page", tenantAdmin, null).path("records").toString())
                .contains("tenant-fixture-admin").doesNotContain(PLATFORM_USER);
        assertThat(read("POST", TENANT + "/add", tenantAdmin, "{\"tenantName\":\"越权租户\"}").path("code").asInt())
                .isEqualTo(403);

        assertThat(labels(tenantAdmin, "sys_user_type")).contains("租户管理员", "普通用户");
        assertThat(labels(tenantAdmin, "sys_user_status")).contains("正常", "禁用");
        assertThat(labels(tenantAdmin, "sys_org_type")).contains("公司", "部门");
        assertThat(labels(platform, "sys_org_type")).isEqualTo(labels(tenantAdmin, "sys_org_type"));
        assertRoleDetail(tenantAdmin, administrator, tenant, mainOrg, adminRole);
        assertRoleDetail(platform, administrator, tenant, mainOrg, adminRole);

        ok("POST", ORG + "/add", tenantAdmin,
                "{\"orgName\":\"回归部门\",\"parentId\":" + mainOrg + ",\"orgType\":\"2\",\"orgStatus\":1}");
        long secondaryOrg = id("sys_org", "org_name", "回归部门", tenant);
        long employee = createUser(platform, tenant, "tenant-fixture-employee", 2, mainOrg, secondaryOrg);
        long mainRole = addRole(tenant, "main-reviewer");
        long secondaryRole = addRole(tenant, "secondary-reviewer");
        bindOrgRoles(platform, tenant, employee, mainOrg, mainRole);
        bindOrgRoles(platform, tenant, employee, secondaryOrg, secondaryRole);

        // 同一账号的默认租户可以不同于当前编辑工作区。
        jdbc.update("UPDATE sys_user_tenant SET is_default = 0 WHERE tenant_id = ? AND user_id = ?", tenant, employee);
        jdbc.update("INSERT INTO sys_user_tenant (tenant_id, user_id, member_type, is_default, status) VALUES (1, ?, 1, 1, 1)", employee);
        jdbc.update("UPDATE sys_user SET tenant_id = 1, user_type = 1 WHERE id = ?", employee);
        jdbc.update("INSERT INTO sys_user_org (tenant_id, user_id, org_id, is_main) VALUES (1, ?, 1, 1)", employee);
        jdbc.update("INSERT INTO sys_user_org_role (tenant_id, user_id, org_id, role_id) VALUES (1, ?, 1, 1)", employee);
        assertRoleDetail(platform, employee, tenant, mainOrg, mainRole);
        ok("POST", USER + "/edit", platform,
                "{\"id\":" + employee + ",\"realName\":\"保留角色的资料更新\",\"roleIds\":[" + mainRole + "]}");
        assertRoleDetail(platform, employee, tenant, mainOrg, mainRole);
        assertThat(jdbc.queryForList("SELECT role_id FROM sys_user_org_role WHERE user_id = ? AND org_id = ?",
                Long.class, employee, secondaryOrg)).containsExactly(secondaryRole);
        long replacement = addRole(tenant, "replacement");
        jdbc.update("INSERT INTO sys_user_role (tenant_id, user_id, role_id) VALUES (?, ?, ?)", tenant, employee, mainRole);
        ok("POST", USER + "/edit", platform, """
                {"id":%d,"realName":"已更新成员","roleIds":[%d]}
                """.formatted(employee, replacement));
        assertRoleDetail(platform, employee, tenant, mainOrg, replacement);
        assertThat(jdbc.queryForList("SELECT role_id FROM sys_user_org_role WHERE user_id = ? AND org_id = ?",
                Long.class, employee, secondaryOrg)).containsExactly(secondaryRole);
        assertThat(jdbc.queryForList("SELECT role_id FROM sys_user_org_role WHERE user_id = ? AND tenant_id = 1",
                Long.class, employee)).containsExactly(1L);
        assertThat(jdbc.queryForList("SELECT role_id FROM sys_user_role WHERE user_id = ? AND tenant_id = ?",
                Long.class, employee, tenant)).isEmpty();
        assertThat(ok("GET", CURRENT, login("tenant-fixture-employee", tenant), null).path("roleIds").toString())
                .isEqualTo("[" + replacement + "]");
        ok("POST", USER + "/" + employee + "/roles/unbind", platform, "[" + replacement + "]");
        assertThat(ok("POST", USER + "/getById?id=" + employee, platform, null).path("roleIds").isEmpty()).isTrue();
        assertThat(switchTenant(platform, 1).path("tenantId").asLong()).isEqualTo(1);
        assertThat(ok("GET", TENANT + "/" + tenant + "/users", platform, null).path("records").toString())
                .contains("tenant-fixture-admin", "tenant-fixture-employee").doesNotContain(PLATFORM_USER);
        assertThat(ok("GET", TENANT + "/" + tenant + "/users?userType=2", platform, null).path("records").toString())
                .contains("tenant-fixture-employee").doesNotContain("tenant-fixture-admin");
    }

    @Test
    void backfillsPartialDictionaryDataIdempotentlyAndKeepsTenantOptions() throws Exception {
        String platform = login(PLATFORM_USER, 1);
        long tenant = createTenant(platform, "部分初始化租户", ",\"bootstrapPackages\":[\"rootOrg\"]");
        jdbc.update("INSERT INTO sys_dict_type (tenant_id, dict_name, dict_type) VALUES (?, '本地用户类型', 'sys_user_type'), (?, '本地用户状态', 'sys_user_status')",
                tenant, tenant);
        jdbc.update("INSERT INTO sys_dict_data (tenant_id, dict_type, dict_value, dict_label) VALUES (?, 'sys_user_type', '1', '本地负责人')", tenant);
        switchTenant(platform, tenant);
        assertThat(labels(platform, "sys_user_type")).contains("本地负责人").doesNotContain("租户管理员");
        assertThat(labels(platform, "sys_user_status")).contains("正常");
        assertThat(labels(platform, "sys_org_type")).contains("公司");
        assertThat(labels(platform, "tenant_custom")).isEqualTo("[]");
        switchTenant(platform, 1);
        JsonNode initialized = ok("POST", TENANT + "/bootstrapBaseData?id=" + tenant, platform, "[\"dictAndConfig\"]");
        assertThat(initialized.path("packageCounts").path("dictTypes").asInt()).isEqualTo(2);
        assertThat(initialized.path("packageCounts").path("dictData").asInt()).isEqualTo(5);
        assertThat(ok("POST", TENANT + "/bootstrapBaseData?id=" + tenant, platform, "[\"dictAndConfig\"]")
                .path("packageCounts").path("dictData").asInt()).isZero();
        switchTenant(platform, tenant);
        assertThat(labels(platform, "sys_user_type")).contains("本地负责人").doesNotContain("租户管理员");
        assertThat(labels(platform, "tenant_custom")).contains("模板私有项");
        ok("POST", "/system/dict/data/add", platform,
                "{\"dictType\":\"sys_org_type\",\"dictLabel\":\"停用测试项\",\"dictValue\":\"9\",\"dictStatus\":0}");
        assertThat(labels(platform, "sys_org_type")).doesNotContain("停用测试项");
    }

    @Test
    void disabledTenantRejectsLoginAndCanBeReenabled() throws Exception {
        String platform = login(PLATFORM_USER, 1);
        long tenant = createTenant(platform, "停用验证租户", ",\"bootstrapPackages\":[\"rootOrg\"]");
        long org = id("sys_org", "org_name", "停用验证租户", tenant);
        switchTenant(platform, tenant);
        createUser(platform, tenant, "tenant-fixture-disabled", 2, org);
        switchTenant(platform, 1);
        String edit = TENANT + "/edit";
        String payload = "{\"id\":" + tenant + ",\"tenantName\":\"停用验证租户\",\"tenantStatus\":";
        ok("POST", edit, platform, payload + "0}");
        assertThat(read("POST", loginPath("tenant-fixture-disabled", tenant), null, null).path("code").asInt())
                .isNotEqualTo(200);
        ok("POST", edit, platform, payload + "1}");
        assertThat(ok("GET", CURRENT, login("tenant-fixture-disabled", tenant), null).path("tenantId").asLong())
                .isEqualTo(tenant);
        ok("POST", TENANT + "/remove?id=" + tenant, platform, null);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM sys_user_tenant WHERE tenant_id = ?",
                Integer.class, tenant)).isZero();
    }

    private long createTenant(String platform, String name, String extraFields) throws Exception {
        ok("POST", TENANT + "/add", platform,
                "{\"tenantName\":\"" + name + "\",\"tenantStatus\":1,\"packageId\":1" + extraFields + "}");
        return jdbc.queryForObject("SELECT id FROM sys_tenant WHERE tenant_name = ?", Long.class, name);
    }

    private void assertPackageDataCopied(long tenant) {
        for (String table : new String[]{"sys_config", "sys_message_template", "sys_message_biz_type",
                "sys_flow_comment_phrase", "sys_flow_spel_template", "sys_data_scope_config"}) {
            assertThat(jdbc.queryForObject("SELECT count(*) FROM " + table + " WHERE tenant_id = ?",
                    Integer.class, tenant)).as(table).isEqualTo(1);
        }
    }

    private long createUser(String platform, long tenant, String username, int userType, Long... orgs) throws Exception {
        ok("POST", USER + "/add", platform, """
                {"username":"%s","realName":"测试成员","password":"%s","userType":%d,"userStatus":1,"orgIds":%s}
                """.formatted(username, PASSWORD, userType, json.writeValueAsString(orgs)));
        return id("sys_user", "username", username, tenant);
    }

    private long addRole(long tenant, String roleKey) {
        jdbc.update("INSERT INTO sys_role (tenant_id, role_name, role_key, data_scope) VALUES (?, ?, ?, 4)",
                tenant, roleKey, roleKey);
        return id("sys_role", "role_key", roleKey, tenant);
    }

    private void bindOrgRoles(String token, long tenant, long user, long org, long role) throws Exception {
        ok("POST", USER + "/" + user + "/org-roles", token,
                "{\"tenantId\":" + tenant + ",\"orgId\":" + org + ",\"roleIds\":[" + role + "]}");
    }

    private void assertRoleDetail(String token, long user, long tenant, long org, long role) throws Exception {
        JsonNode detail = ok("POST", USER + "/getById?id=" + user, token, null);
        assertThat(detail.path("tenantId").asLong()).isEqualTo(tenant);
        assertThat(detail.path("mainOrgId").asLong()).isEqualTo(org);
        assertThat(detail.path("roleIds").toString()).isEqualTo("[" + role + "]");
    }

    private long id(String table, String column, String name, long tenant) {
        return jdbc.queryForObject("SELECT id FROM " + table + " WHERE " + column + " = ? AND tenant_id = ?",
                Long.class, name, tenant);
    }

    private String login(String name, long tenant) throws Exception {
        return ok("POST", loginPath(name, tenant), null, null).asText();
    }

    private static String loginPath(String name, long tenant) {
        return SESSION_PATH + "?account=" + name + "&password=" + PASSWORD + "&tenantId=" + tenant;
    }

    private JsonNode switchTenant(String token, long tenant) throws Exception {
        return ok("POST", TENANT + "/switch?tenantId=" + tenant, token, null);
    }

    private String labels(String token, String type) throws Exception {
        return ok("GET", DICT + type, token, null).toString();
    }

    private JsonNode ok(String method, String path, String token, String body) throws Exception {
        JsonNode result = read(method, path, token, body);
        assertThat(result.path("code").asInt()).as("%s %s %s", method, path, result).isEqualTo(200);
        return result.path("data");
    }

    private JsonNode read(String method, String path, String token, String body) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .timeout(Duration.ofSeconds(10));
        if (token != null) {
            request.header(StpUtil.getTokenName(), token);
        }
        if (body != null) {
            request.header("Content-Type", "application/json");
        }
        HttpResponse<String> response = http.send(request.method(method, body == null
                ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body)).build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).as("%s %s %s", method, path, response.body()).isEqualTo(200);
        return json.readTree(response.body());
    }
}
