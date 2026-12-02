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
import com.mdframe.forge.admin.fieldacl.RoleFieldPermissionFixture.Actor;
import com.mdframe.forge.starter.auth.config.StpInterfaceImpl;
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
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import static com.mdframe.forge.admin.fieldacl.RoleFieldPermissionFixture.FIXTURE_SESSION;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = RoleFieldPermissionFixture.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.config.name=field-permission-test")
@DirtiesContext
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RoleFieldPermissionHttpTest {

    private static final String ACCESS = "/system/fieldPermission";
    private static final String SAVE = ACCESS + "?scope=role";
    private static final String EFFECTIVE = ACCESS + "/effective?objectCode=employee";
    private static final String DETAIL = "/employee/getById?id=1";
    private static final String HIDE_PHONE = """
            {"objectCode":"employee","roleId":"11","changes":[
                {"fieldCode":"phone","level":"HIDDEN"}, {"fieldCode":"deptId","level":"MASKED"},
                {"fieldCode":"email","level":"READ_ONLY"}, {"fieldCode":"position","level":"EDITABLE"}
            ]}
            """;

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    @Autowired
    private ObjectMapper json;
    @Autowired
    private DataSource dataSource;
    @LocalServerPort
    private int port;
    private SaTokenContext priorContext;
    private SaTokenDao priorDao;
    private StpInterface priorPermissions;

    @BeforeAll
    void enableTestSessions() {
        priorContext = SaManager.getSaTokenContext();
        priorDao = SaManager.getSaTokenDao();
        priorPermissions = SaManager.getStpInterface();
        SaManager.setSaTokenContext(new SaTokenContextForThreadLocal());
        SaManager.setSaTokenDao(new SaTokenDaoDefaultImpl());
        SaManager.setStpInterface(new StpInterfaceImpl());
    }

    @AfterAll
    void restoreSessions() {
        SaManager.setStpInterface(priorPermissions);
        SaManager.setSaTokenDao(priorDao);
        SaManager.setSaTokenContext(priorContext);
    }

    @Test
    void persistedRoleRulesApplyToListDetailAndWrites() throws Exception {
        String admin = login(Actor.ADMIN);
        String operator = login(Actor.FIELD_OPERATOR);
        String hr = login(Actor.HR_OPERATOR);
        String both = login(Actor.BOTH_ROLES);
        assertThat(success("GET", ACCESS + "/roles", admin, null).toString())
                .contains("现场人员", "人事专员").doesNotContain("其他租户角色", "停用角色");
        assertThat(success("GET", ACCESS + "/targets", admin, null).get(0).toString())
                .contains("员工管理", "phone");

        success("POST", SAVE, admin, accessChange(12, "phone", "EDITABLE"));
        success("POST", SAVE, admin, HIDE_PHONE);
        assertThat(success("GET", ACCESS + "/employee", admin, null).path("roleGrants").size()).isEqualTo(5);
        JsonNode effective = success("GET", EFFECTIVE, operator, null);
        assertThat(effective.path("hiddenFields").toString()).isEqualTo("[\"phone\"]");
        assertThat(effective.path("readonlyFields").toString()).contains("\"email\"", "\"deptId\"");
        assertProtected(success("POST", DETAIL, operator, null));
        assertProtected(success("GET", "/employee/page", operator, null).path("records").get(0));
        assertProtected(success("POST", DETAIL, both, null));
        JsonNode hrEmployee = success("POST", DETAIL, hr, null);
        assertThat(hrEmployee.path("phone").asText()).isEqualTo("13900000000");
        assertThat(hrEmployee.path("deptId").asLong()).isEqualTo(73);
        assertCode("GET", "/employee/page?phone=139", operator, null, 403);

        success("POST", "/employee/edit", operator, """
                {"id":1,"phone":"111","deptId":123,"email":"changed@local.test","position":"经理"}
                """);
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        assertThat(jdbc.queryForMap("SELECT phone, dept_id, email, position FROM sys_employee WHERE id=1"))
                .containsEntry("PHONE", "13900000000").containsEntry("DEPT_ID", 73L)
                .containsEntry("EMAIL", "example@local.test").containsEntry("POSITION", "经理");

        success("POST", SAVE, admin, accessChange(11, "phone", "INHERIT"));
        assertThat(success("POST", DETAIL, operator, null).path("phone").asText()).isEqualTo("13900000000");
        assertThat(success("GET", ACCESS + "/employee", admin, null).path("roleGrants").size()).isEqualTo(4);
    }

    @Test
    void authorizationIsRequiredAndOtherTenantKeepsItsLegacyRules() throws Exception {
        String admin = login(Actor.ADMIN);
        String operator = login(Actor.FIELD_OPERATOR);
        String otherTenant = login(Actor.OTHER_TENANT);
        assertCode("GET", EFFECTIVE, null, null, 401);
        assertCode("GET", ACCESS + "/targets", operator, null, 403);
        assertCode("POST", SAVE, operator, HIDE_PHONE, 403);
        assertCode("POST", SAVE, admin, accessChange(13, "empNo", "HIDDEN"), 403);
        assertCode("POST", SAVE, admin, accessChange(14, "empNo", "HIDDEN"), 403);
        assertCode("POST", SAVE, admin, accessChange(11, "unregisteredField", "HIDDEN"), 400);
        assertCode("POST", SAVE, admin, accessChange(11, "phone", "HIDDEN").replace("employee", "unknown"), 400);
        assertThat(success("GET", EFFECTIVE, otherTenant, null).path("readonlyFields").toString())
                .isEqualTo("[\"empNo\"]");
        JsonNode upgraded = success("GET", EFFECTIVE.replace("employee", "legacy_employee"), otherTenant, null);
        assertThat(upgraded.path("maskedFields").get(0).path("maskRule").asText()).isEqualTo("ALL_STAR");
    }

    @Test
    void savesAndAppliesRoleSpecificMaskRules() throws Exception {
        String admin = login(Actor.ADMIN);
        String operator = login(Actor.FIELD_OPERATOR);
        String hr = login(Actor.HR_OPERATOR);
        String both = login(Actor.BOTH_ROLES);

        success("POST", SAVE, admin, maskChange(11, "PHONE", ""));
        success("POST", SAVE, admin, maskChange(12, "CUSTOM", "号码已隐藏"));
        assertCode("POST", SAVE, admin, maskChange(12, "CUSTOM", "  "), 400);
        assertThat(success("GET", ACCESS + "/employee", admin, null).path("roleGrants").toString())
                .contains("\"maskRule\":\"PHONE\"", "\"maskPattern\":\"号码已隐藏\"");
        assertThat(success("POST", DETAIL, operator, null).path("phone").asText()).isEqualTo("139****0000");
        assertThat(success("POST", DETAIL, hr, null).path("phone").asText()).isEqualTo("号码已隐藏");
        assertThat(success("POST", DETAIL, both, null).path("phone").asText()).isEqualTo("****");

        success("POST", SAVE, admin, maskChange(12, "PHONE", ""));
        assertThat(success("POST", DETAIL, both, null).path("phone").asText()).isEqualTo("139****0000");
        success("POST", SAVE, admin, accessChange(11, "phone", "INHERIT"));
        success("POST", SAVE, admin, accessChange(12, "phone", "INHERIT"));
    }

    private static String maskChange(long role, String rule, String pattern) {
        return """
                {"objectCode":"employee","roleId":"%d","changes":[
                  {"fieldCode":"phone","level":"MASKED","maskRule":"%s","maskPattern":"%s"}]}
                """.formatted(role, rule, pattern);
    }

    private void assertProtected(JsonNode employee) {
        assertThat(employee.path("id").asLong()).isEqualTo(1);
        assertThat(employee.has("phone")).isFalse();
        assertThat(employee.path("deptId").asText()).isEqualTo("****");
        assertThat(employee.has("deptIdName")).isFalse();
        assertThat(employee.path("email").asText()).isEqualTo("example@local.test");
    }

    private static String accessChange(long role, String field, String level) {
        return """
                {"objectCode":"employee","roleId":"%d","changes":[{"fieldCode":"%s","level":"%s"}]}
                """.formatted(role, field, level);
    }

    private String login(Actor actor) throws IOException, InterruptedException {
        HttpResponse<String> response = request("POST", FIXTURE_SESSION + "?actor=" + actor, null, null);
        assertThat(response.statusCode()).isEqualTo(200);
        return response.body();
    }

    private JsonNode success(String method, String path, String token, String body) throws Exception {
        return assertCode(method, path, token, body, 200).path("data");
    }

    private JsonNode assertCode(String method, String path, String token, String body, int code) throws Exception {
        HttpResponse<String> response = request(method, path, token, body);
        assertThat(response.headers().firstValue("Content-Type").orElse("")).contains("application/json");
        JsonNode payload = json.readTree(response.body());
        assertThat(payload.path("code").asInt()).as("%s %s: %s", method, path, response.body()).isEqualTo(code);
        return payload;
    }

    private HttpResponse<String> request(String method, String path, String token, String body)
            throws IOException, InterruptedException {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .timeout(Duration.ofSeconds(10));
        if (token != null) {
            request.header(StpUtil.getTokenName(), token);
        }
        if (body != null) {
            request.header("Content-Type", "application/json");
        }
        request.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }
}
