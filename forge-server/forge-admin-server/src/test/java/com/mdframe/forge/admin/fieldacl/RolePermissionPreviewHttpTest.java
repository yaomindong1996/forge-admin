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
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.annotation.DirtiesContext;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

import static com.mdframe.forge.admin.fieldacl.RoleFieldPermissionFixture.FIXTURE_SESSION;
import static com.mdframe.forge.admin.fieldacl.LowcodePermissionPreviewFixture.CONFIG_KEY;
import static com.mdframe.forge.admin.fieldacl.PortalPermissionPreviewFixture.PORTAL_RUNTIME;
import static com.mdframe.forge.admin.fieldacl.PortalPermissionPreviewFixture.RESTRICTED_RUNTIME;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = {RolePermissionPreviewFixture.class, LowcodePermissionPreviewFixture.class},
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"spring.config.name=field-permission-test", "forge.test.role-preview=true",
                "forge.test.lowcode-preview=true"})
@DirtiesContext
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RolePermissionPreviewHttpTest {

    private static final String PREVIEW = "/system/role/11/permission-preview";
    private static final String SELECTION = "?resourceId=410&clientCode=pc&userId=22&orgId=73";
    private static final String FIELD_ACCESS = "/system/fieldPermission?scope=role";
    private static final String EXPORT = "/employee/export";
    private static final String LOWCODE = "/ai/crud/" + CONFIG_KEY;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    @LocalServerPort
    private int port;
    @Autowired
    private ObjectMapper json;

    private SaTokenContext previousContext;
    private SaTokenDao previousDao;
    private StpInterface previousPermissions;

    @BeforeAll
    void configureSessions() {
        previousContext = SaManager.getSaTokenContext();
        previousDao = SaManager.getSaTokenDao();
        previousPermissions = SaManager.getStpInterface();
        SaManager.setSaTokenContext(new SaTokenContextForThreadLocal());
        SaManager.setSaTokenDao(new SaTokenDaoDefaultImpl());
        SaManager.setStpInterface(new StpInterfaceImpl());
    }

    @AfterAll
    void restoreSessions() {
        SaManager.setStpInterface(previousPermissions);
        SaManager.setSaTokenDao(previousDao);
        SaManager.setSaTokenContext(previousContext);
    }

    @Test
    void rolePreviewMatchesRealEmployeeListDetailAndWorkbook() throws Exception {
        String administrator = login(Actor.ADMIN);
        String staff = login(Actor.FIELD_OPERATOR);
        JsonNode candidates = success("GET", PREVIEW + "/subjects", administrator, null);
        assertThat(candidates.toString()).contains("普通员工管理员", "研发部")
                .doesNotContain("停用员工", "财务部", "其它租户成员");

        success("POST", FIELD_ACCESS, administrator, """
                {"objectCode":"employee","roleId":"11","changes":[
                    {"fieldCode":"phone","level":"MASKED","maskRule":"PHONE"},
                    {"fieldCode":"email","level":"HIDDEN"}]}
                """);
        JsonNode result = success("GET", PREVIEW + SELECTION, administrator, null);
        assertThat(result.at("/page/accessible").asBoolean()).isTrue();
        assertThat(result.at("/dataScope/type").asText()).isEqualTo("ORG");
        assertThat(result.at("/dataScope/description").asText()).contains("研发部");
        assertThat(result.path("actions").toString()).contains("\"key\":\"list\"", "\"key\":\"detail\"", "\"key\":\"export\"")
                .doesNotContain("\"allowed\":false");
        assertThat(success("GET", EXPORT + "/availability", staff, null).asBoolean()).isTrue();
        assertThat(fieldLevel(result, "phone")).isEqualTo("MASKED");
        assertThat(fieldLevel(result, "email")).isEqualTo("HIDDEN");
        assertThat(result.toString()).doesNotContain("13900000000", "example@local.test");

        JsonNode records = success("GET", "/employee/page", staff, null).path("records");
        assertThat(records).hasSize(1);
        JsonNode detail = success("POST", "/employee/getById?id=1", staff, null);
        for (JsonNode row : new JsonNode[] {records.get(0), detail}) {
            assertThat(row.path("empNo").asText()).isEqualTo("EMP-001");
            assertThat(row.path("phone").asText()).isEqualTo("139****0000");
            assertThat(row.has("email")).isFalse();
        }
        assertOutsideScope(staff, 2);
        assertOutsideScope(staff, 3);
        assertWorkbook(staff, detail.path("phone").asText());
    }

    @Test
    void previewRejectsUnauthorizedSubjectsAndExplainsEmployeeOperationDenials() throws Exception {
        String administrator = login(Actor.ADMIN);
        String staff = login(Actor.FIELD_OPERATOR);
        String viewer = login(Actor.HR_OPERATOR);
        JsonNode forbidden = payload("GET", PREVIEW + SELECTION, staff, null);
        assertThat(forbidden.path("code").asInt()).isEqualTo(403);
        assertThat(payload("GET", PREVIEW + SELECTION.replace("orgId=73", "orgId=74"), administrator, null)
                .path("code").asInt()).isNotEqualTo(200);
        assertThat(payload("GET", "/system/role/13/permission-preview/subjects", administrator, null)
                .path("code").asInt()).isNotEqualTo(200);

        JsonNode preview = success("GET", PREVIEW.replace("/11/", "/12/")
                + SELECTION.replace("userId=22", "userId=23"), administrator, null);
        assertThat(preview.at("/actions/0/allowed").asBoolean()).isTrue();
        JsonNode detail = preview.path("actions").get(1);
        assertThat(detail.path("key").asText()).isEqualTo("detail");
        assertThat(detail.path("allowed").asBoolean()).isFalse();
        assertThat(detail.path("reason").asText()).isEqualTo("接口权限未授权");
        assertThat(payload("POST", "/employee/getById?id=1", viewer, null).path("code").asInt()).isEqualTo(403);
        JsonNode export = preview.path("actions").get(2);
        assertThat(export.path("key").asText()).isEqualTo("export");
        assertThat(export.path("allowed").asBoolean()).isFalse();
        assertThat(success("GET", EXPORT + "/availability", viewer, null).asBoolean()).isFalse();
        assertThat(payload("POST", EXPORT, viewer, "{}").path("code").asInt()).isEqualTo(403);
    }

    @Test
    void publishedLowcodePreviewMatchesObjectScopeAndFieldAccessInThreeReadSurfaces() throws Exception {
        String administrator = login(Actor.ADMIN);
        String staff = login(Actor.FIELD_OPERATOR);
        success("POST", FIELD_ACCESS, administrator, """
                {"objectCode":"preview_purchase","roleId":"11","changes":[
                    {"fieldCode":"phone","level":"MASKED","maskRule":"PHONE"},
                    {"fieldCode":"secretAmount","level":"HIDDEN"}]}
                """);

        JsonNode preview = success("GET", PREVIEW + selection("430", "pc"), administrator, null);
        assertThat(preview.at("/dataScope/type").asText()).isEqualTo("SELF");
        assertThat(action(preview, "list").path("allowed").asBoolean()).isTrue();
        assertThat(action(preview, "detail").path("allowed").asBoolean()).isTrue();
        assertThat(action(preview, "export").path("allowed").asBoolean()).isTrue();
        assertThat(preview.path("fields").toString()).doesNotContain("draftOnly", "13900000000");
        assertThat(fieldLevel(preview, "phone")).isEqualTo("MASKED");
        assertThat(fieldLevel(preview, "secretAmount")).isEqualTo("HIDDEN");
        assertRuntimeOperationAccess(staff, preview);

        JsonNode listed = success("GET", LOWCODE + "/page", staff, null).path("records");
        assertThat(listed).hasSize(1);
        JsonNode detail = success("GET", LOWCODE + "/1", staff, null);
        for (JsonNode row : new JsonNode[] {listed.get(0), detail}) {
            assertThat(row.path("title").asText()).isEqualTo("PO-001");
            assertThat(row.path("phone").asText()).isEqualTo("139****0000");
            assertThat(row.has("secretAmount")).isFalse();
        }
        for (int id : new int[] {2, 3, 4}) {
            JsonNode denied = success("GET", LOWCODE + "/" + id, staff, null);
            assertThat(denied.isNull() || denied.isMissingNode()).isTrue();
        }

        assertThat(singleWorkbookRow(staff, LOWCODE + "/export")).containsOnly(
                Map.entry("采购单号", "PO-001"), Map.entry("联系人手机", "139****0000"));
    }

    @Test
    void lowcodePreviewExplainsEntryRestrictionsAndDeniedExport() throws Exception {
        String administrator = login(Actor.ADMIN);
        String viewer = login(Actor.HR_OPERATOR);
        JsonNode draft = success("GET", PREVIEW + selection("431", "pc"), administrator, null);
        assertThat(draft.at("/dataScope/description").asText()).contains("尚未发布");
        assertThat(draft.path("fields")).isEmpty();
        JsonNode form = success("GET", PREVIEW + selection("432", "pc"), administrator, null);
        assertThat(form.path("actions").get(0).path("reason").asText()).isEqualTo("此入口用于填写表单");
        JsonNode mobile = success("GET", PREVIEW + selection("433", "h5"), administrator, null);
        assertThat(mobile.path("actions").get(0).path("allowed").asBoolean()).isTrue();
        assertThat(mobile.path("actions").get(2).path("reason").asText()).isEqualTo("移动端页面未提供导出入口");

        JsonNode readingRole = success("GET", PREVIEW.replace("/11/", "/12/")
                + selection("430", "pc").replace("userId=22", "userId=23"), administrator, null);
        assertThat(readingRole.path("actions").get(0).path("allowed").asBoolean()).isTrue();
        assertThat(readingRole.path("actions").get(1).path("allowed").asBoolean()).isFalse();
        assertThat(readingRole.path("actions").get(2).path("allowed").asBoolean()).isFalse();
        assertRuntimeOperationAccess(viewer, readingRole);
        assertThat(payload("GET", LOWCODE + "/1", viewer, null).path("code").asInt()).isEqualTo(403);
        assertThat(payload("POST", LOWCODE + "/export", viewer, "{}").path("code").asInt()).isEqualTo(403);
    }

    @Test
    void portalPreviewUsesThePublishedHomeAndEachObjectBlockConfiguration() throws Exception {
        String administrator = login(Actor.ADMIN);
        String staff = login(Actor.FIELD_OPERATOR);
        JsonNode published = success("GET", PORTAL_RUNTIME, staff, null);
        String options = published.at("/application/options").asText();
        assertThat(options).contains("\"homePageId\":\"page_purchase\"", "采购概览")
                .doesNotContain("采购内部页", "尚未发布的门户草稿");

        JsonNode home = success("GET", PREVIEW + selection("440", "pc"), administrator, null);
        JsonNode mounted = success("GET", PREVIEW + selection("441", "pc"), administrator, null);
        assertThat(home.path("pageName").asText()).isEqualTo("采购概览");
        assertThat(home.at("/page/accessible").asBoolean()).isTrue();
        assertThat(home.path("sections")).isEqualTo(mounted.path("sections"));
        assertThat(home.path("sections")).hasSize(3);
        assertThat(home.at("/sections/0/title").asText()).isEqualTo("采购登记");
        assertThat(home.at("/sections/0/actions/2/allowed").asBoolean()).isTrue();
        assertThat(home.at("/sections/1/actions/2/reason").asText()).isEqualTo("页面未开启导出入口");
        assertThat(home.at("/sections/2/actions/0/reason").asText()).isEqualTo("此入口用于填写表单");
        for (JsonNode section : home.path("sections")) {
            assertThat(section.at("/dataScope/type").asText()).isEqualTo("SELF");
        }
    }

    @Test
    void portalPreviewExplainsApplicationPageAndRuntimeGrantsSeparately() throws Exception {
        String administrator = login(Actor.ADMIN);
        String staff = login(Actor.FIELD_OPERATOR);
        String viewer = login(Actor.HR_OPERATOR);
        JsonNode privatePage = success("GET", PREVIEW + selection("442", "pc"), administrator, null);
        assertThat(privatePage.at("/page/reason").asText()).isEqualTo("该成员无法打开所选门户页面");
        assertThat(privatePage.at("/page/shownInMenu").asBoolean()).isTrue();
        assertThat(privatePage.path("sections")).isEmpty();

        JsonNode restricted = success("GET", PREVIEW + selection("443", "pc"), administrator, null);
        assertThat(restricted.at("/page/reason").asText()).isEqualTo("暂无访问该应用门户的权限");
        assertThat(payload("GET", RESTRICTED_RUNTIME, staff, null).path("message").asText())
                .isEqualTo(restricted.at("/page/reason").asText());

        JsonNode viewerPreview = success("GET", PREVIEW.replace("/11/", "/12/")
                + selection("441", "pc").replace("userId=22", "userId=23"), administrator, null);
        assertThat(viewerPreview.at("/page/reason").asText()).isEqualTo("未授予应用门户的访问权限");
        assertThat(payload("GET", PORTAL_RUNTIME, viewer, null).path("code").asInt()).isEqualTo(403);
    }

    @Test
    void registeredBusinessPageExplainsButtonAndAssociatedApiForBothOrdinaryRoles() throws Exception {
        String administrator = login(Actor.ADMIN);
        String staff = login(Actor.FIELD_OPERATOR);
        String viewer = login(Actor.HR_OPERATOR);
        JsonNode allowed = success("GET", PREVIEW + selection("460", "pc"), administrator, null);
        JsonNode denied = success("GET", viewerPreview("460", "pc"), administrator, null);
        assertThat(action(allowed, "resource:461").path("allowed").asBoolean()).isTrue();
        assertThat(action(denied, "resource:461").path("reason").asText()).isEqualTo("关联接口权限未授权");
        for (String token : new String[] {staff, viewer}) {
            assertThat(success("GET", "/business/sample-purchase-order/page", token, null)
                    .at("/records/0/orderNo").asText()).isEqualTo("MANUAL-001");
        }
        String detail = "/business/sample-purchase-order/getById?id=9001";
        assertThat(success("POST", detail, staff, null).path("orderNo").asText()).isEqualTo("MANUAL-001");
        assertThat(payload("POST", detail, viewer, null).path("code").asInt()).isEqualTo(403);
    }

    @Test
    void ordinaryRolesMatchCreateEditAndDeleteOfPublishedObject() throws Exception {
        String administrator = login(Actor.ADMIN);
        String staff = login(Actor.FIELD_OPERATOR);
        String viewer = login(Actor.HR_OPERATOR);
        JsonNode allowed = success("GET", PREVIEW + selection("430", "pc"), administrator, null);
        JsonNode denied = success("GET", viewerPreview("430", "pc"), administrator, null);
        for (String key : new String[] {"create", "update", "delete"}) {
            assertThat(action(allowed, key).path("allowed").asBoolean()).isTrue();
            assertThat(action(denied, key).path("allowed").asBoolean()).isFalse();
        }
        assertThat(action(allowed, "update").path("condition").asText()).contains("数据范围");
        assertThat(payload("POST", LOWCODE, viewer, "{}").path("code").asInt()).isEqualTo(403);
        assertThat(payload("PUT", LOWCODE, viewer, "{}").path("code").asInt()).isEqualTo(403);
        assertThat(payload("DELETE", LOWCODE + "/1", viewer, null).path("code").asInt()).isEqualTo(403);
        String id = success("POST", LOWCODE, staff, "{\"title\":\"PREVIEW-CREATE\"}").path("id").asText();
        assertThat(id).isNotBlank();
        success("PUT", LOWCODE, staff, "{\"id\":" + id + ",\"title\":\"PREVIEW-EDIT\"}");
        assertThat(success("GET", LOWCODE + "/" + id, staff, null).path("title").asText()).isEqualTo("PREVIEW-EDIT");
        assertThat(payload("PUT", LOWCODE, staff, "{\"id\":2,\"title\":\"OUTSIDE-SCOPE\"}")
                .path("code").asInt()).isNotEqualTo(200);
        assertThat(payload("DELETE", LOWCODE + "/2", staff, null).path("code").asInt()).isNotEqualTo(200);
        success("DELETE", LOWCODE + "/" + id, staff, null);
        JsonNode deleted = success("GET", LOWCODE + "/" + id, staff, null);
        assertThat(deleted.isNull() || deleted.isMissingNode()).isTrue();
    }

    @Test
    void approvalPreviewChecksTheControllerGuardsAndLabelsTaskConditions() throws Exception {
        String administrator = login(Actor.ADMIN);
        String staff = login(Actor.FIELD_OPERATOR);
        String viewer = login(Actor.HR_OPERATOR);
        JsonNode allowed = success("GET", PREVIEW + selection("430", "pc"), administrator, null);
        JsonNode denied = success("GET", viewerPreview("430", "pc"), administrator, null);
        assertThat(action(allowed, "startFlow").path("condition").asText()).contains("单据");
        assertThat(action(allowed, "handleApproval").path("condition").asText()).contains("待办");
        assertThat(action(denied, "startFlow").path("allowed").asBoolean()).isFalse();
        assertThat(action(denied, "handleApproval").path("allowed").asBoolean()).isFalse();
        String start = "/ai/business/flow/start";
        String complete = "/ai/business/flow/task-action";
        success("POST", start, staff, "{\"objectCode\":\"purchase_record\",\"recordId\":1}");
        success("POST", complete, staff, "{\"taskId\":\"fixture-task\",\"action\":\"approve\"}");
        assertThat(payload("POST", start, viewer, "{}").path("code").asInt()).isEqualTo(403);
        assertThat(payload("POST", complete, viewer, "{}").path("code").asInt()).isEqualTo(403);
    }

    @Test
    void h5PreviewMatchesPublishedPortalAndNativeRuntimeUsingH5Sessions() throws Exception {
        String administrator = login(Actor.ADMIN);
        String member = login(Actor.FIELD_OPERATOR, "h5");
        String viewer = login(Actor.HR_OPERATOR, "h5");
        JsonNode portal = success("GET", PREVIEW + selection("446", "h5"), administrator, null);
        assertThat(portal.path("pageName").asText()).isEqualTo("移动采购概览");
        assertThat(portal.at("/page/accessible").asBoolean()).isTrue();
        assertThat(success("GET", PORTAL_RUNTIME, member, null).at("/application/options").asText())
                .contains("page_mobile");
        JsonNode published = success("GET", PREVIEW + selection("447", "h5"), administrator, null);
        JsonNode denied = success("GET", viewerPreview("447", "h5"), administrator, null);
        for (String key : new String[] {"create", "update"}) {
            assertThat(action(published, key).path("allowed").asBoolean()).isTrue();
            assertThat(action(denied, key).path("allowed").asBoolean()).isFalse();
        }
        assertThat(action(published, "export").path("reason").asText()).isEqualTo("移动端页面未提供导出入口");
        JsonNode actual = success("GET", "/ai/crud-config/render/" + CONFIG_KEY, member, null).path("operationAccess");
        assertThat(actual.path("create")).isEqualTo(action(published, "create").path("allowed"));
        assertThat(actual.path("update")).isEqualTo(action(published, "update").path("allowed"));
        assertThat(success("GET", LOWCODE + "/page", member, null).path("records")).hasSize(1);
        assertThat(payload("POST", LOWCODE, viewer, "{\"title\":\"DENIED\"}").path("code").asInt()).isEqualTo(403);
    }

    private static JsonNode action(JsonNode preview, String key) {
        for (JsonNode action : preview.path("actions")) {
            if (key.equals(action.path("key").asText())) {
                return action;
            }
        }
        throw new AssertionError("预览缺少操作 " + key);
    }

    private static String viewerPreview(String resourceId, String client) {
        return PREVIEW.replace("/11/", "/12/") + selection(resourceId, client).replace("userId=22", "userId=23");
    }

    private static String selection(String resourceId, String client) {
        return "?resourceId=" + resourceId + "&clientCode=" + client + "&userId=22&orgId=73";
    }

    private void assertRuntimeOperationAccess(String token, JsonNode preview) throws Exception {
        JsonNode access = success("GET", "/ai/crud-config/render/" + CONFIG_KEY, token, null).path("operationAccess");
        assertThat(access.path("configKey").asText()).isEqualTo(CONFIG_KEY);
        assertThat(access.path("detail").isBoolean()).isTrue();
        assertThat(access.path("detail")).isEqualTo(preview.at("/actions/1/allowed"));
        assertThat(access.path("export").isBoolean()).isTrue();
        assertThat(access.path("export")).isEqualTo(preview.at("/actions/2/allowed"));
    }

    private void assertWorkbook(String staff, String expectedPhone) throws Exception {
        assertThat(singleWorkbookRow(staff, EXPORT)).containsEntry("工号", "EMP-001")
                .containsEntry("手机号", expectedPhone).doesNotContainKey("邮箱");
    }

    private Map<String, String> singleWorkbookRow(String staff, String path) throws Exception {
        HttpResponse<byte[]> response = request("POST", path, staff, "{}");
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Content-Type")).hasValueSatisfying(
                value -> assertThat(value).contains("spreadsheetml.sheet"));
        try (var workbook = WorkbookFactory.create(new ByteArrayInputStream(response.body()))) {
            var sheet = workbook.getSheetAt(0);
            assertThat(sheet.getLastRowNum()).isEqualTo(1);
            Row headers = sheet.getRow(0);
            Row row = sheet.getRow(1);
            DataFormatter formatter = new DataFormatter();
            Map<String, String> cells = new LinkedHashMap<>();
            headers.forEach(cell -> cells.put(cell.getStringCellValue(),
                    formatter.formatCellValue(row.getCell(cell.getColumnIndex()))));
            return cells;
        }
    }

    private void assertOutsideScope(String staff, long id) throws Exception {
        JsonNode detail = success("POST", "/employee/getById?id=" + id, staff, null);
        assertThat(detail.isNull() || detail.isMissingNode()).isTrue();
    }

    private static String fieldLevel(JsonNode preview, String code) {
        for (JsonNode field : preview.path("fields")) {
            if (code.equals(field.path("code").asText())) {
                return field.path("level").asText();
            }
        }
        throw new AssertionError("预览缺少字段 " + code);
    }

    private String login(Actor actor) throws Exception {
        return login(actor, "pc");
    }

    private String login(Actor actor, String client) throws Exception {
        HttpResponse<byte[]> response = request("POST", FIXTURE_SESSION + "?actor=" + actor + "&client=" + client, null, null);
        assertThat(response.statusCode()).isEqualTo(200);
        return new String(response.body(), StandardCharsets.UTF_8);
    }

    private JsonNode success(String method, String path, String token, String body) throws Exception {
        JsonNode payload = payload(method, path, token, body);
        assertThat(payload.path("code").asInt()).as("%s %s: %s", method, path, payload).isEqualTo(200);
        return payload.path("data");
    }

    private JsonNode payload(String method, String path, String token, String body) throws Exception {
        return json.readTree(request(method, path, token, body).body());
    }

    private HttpResponse<byte[]> request(String method, String path, String token, String body) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .timeout(Duration.ofSeconds(10));
        if (token != null) {
            builder.header(StpUtil.getTokenName(), token);
        }
        if (body != null) {
            builder.header("Content-Type", "application/json");
        }
        builder.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
        return http.send(builder.build(), HttpResponse.BodyHandlers.ofByteArray());
    }
}
