package com.mdframe.forge.plugin.generator.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mdframe.forge.plugin.generator.domain.entity.AiCrudConfig;
import com.mdframe.forge.plugin.generator.domain.entity.AiCrudExportTask;
import com.mdframe.forge.plugin.generator.dto.DynamicCrudQuery;
import com.mdframe.forge.plugin.generator.enums.DynamicCrudExportStatus;
import com.mdframe.forge.plugin.generator.mapper.AiCrudExportTaskMapper;
import com.mdframe.forge.plugin.generator.service.excel.DynamicCrudExcelValueAdapter;
import com.mdframe.forge.plugin.generator.service.formula.VirtualFormulaRuntime;
import com.mdframe.forge.starter.core.context.LoginUserContextHolder;
import com.mdframe.forge.starter.core.exception.BusinessException;
import com.mdframe.forge.starter.core.session.LoginUser;
import com.mdframe.forge.starter.core.session.SessionHelper;
import com.mdframe.forge.starter.datascope.context.DataScopeContext;
import com.mdframe.forge.starter.datascope.model.FieldAccessLevel;
import com.mdframe.forge.starter.datascope.model.FieldAclDecision;
import com.mdframe.forge.starter.datascope.service.IDataScopeService;
import com.mdframe.forge.starter.datascope.service.IFieldPermissionService;
import com.mdframe.forge.starter.excel.spi.ExcelConfigProvider;
import com.mdframe.forge.starter.file.core.FileManager;
import com.mdframe.forge.starter.file.model.FileMetadata;
import com.mdframe.forge.starter.tenant.context.TenantContextHolder;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DynamicCrudFieldPermissionExportTest {

    private static final String CONFIG_KEY = "sample_purchase";
    private static final long TASK_ID = 58L;

    private final DynamicCrudService crud = mock(DynamicCrudService.class);
    private final DynamicCrudAsyncExportWorker worker = mock(DynamicCrudAsyncExportWorker.class);
    private final IFieldPermissionService permissions = mock(IFieldPermissionService.class);
    private final AiCrudExportTaskMapper tasks = mock(AiCrudExportTaskMapper.class);
    private final IDataScopeService dataScopes = mock(IDataScopeService.class);
    private final DataScopeContext objectScope = new DataScopeContext();
    private final FileManager files = mock(FileManager.class);
    private final ObjectMapper json = new ObjectMapper();
    private final DynamicCrudFieldValuePipeline pipeline = new DynamicCrudFieldValuePipeline(
            json, null, null, null, null, mock(VirtualFormulaRuntime.class), permissions);

    @Test
    void asyncWorkbookUsesTheSubmittingRoleAndProtectsMaskedAndHiddenColumns() throws Exception {
        DynamicCrudExcelService export = exportService();
        AiCrudConfig config = config();
        configureWorkbookInput(config);

        LoginUser actor = new LoginUser();
        actor.setUserId(8L);
        actor.setTenantId(3L);
        actor.setRoleIds(List.of(41L));
        DynamicCrudQuery query = new DynamicCrudQuery();
        try (var ignored = LoginUserContextHolder.open(actor)) {
            export.exportExcel(CONFIG_KEY, query, new MockHttpServletResponse());
        }

        ArgumentCaptor<DynamicCrudExcelService.ExportExecutionContext> job =
                ArgumentCaptor.forClass(DynamicCrudExcelService.ExportExecutionContext.class);
        verify(worker).executeAsync(eq(TASK_ID), eq(CONFIG_KEY), eq(query), job.capture());
        configureUpload();
        CompletableFuture.runAsync(() -> {
            export.executeAsyncExportTask(TASK_ID, CONFIG_KEY, query, job.getValue());
            assertThat(LoginUserContextHolder.current()).isNull();
        }).get(10, TimeUnit.SECONDS);

        ArgumentCaptor<AiCrudExportTask> updated = ArgumentCaptor.forClass(AiCrudExportTask.class);
        verify(tasks, atLeastOnce()).updateById(updated.capture());
        assertThat(updated.getValue().getStatus()).isEqualTo(DynamicCrudExportStatus.SUCCESS.getCode());
    }

    @Test
    void fieldAclAppliesToPhysicalColumnsInFiltersAndWrites() {
        AiCrudConfig config = config();
        FieldAclDecision decision = FieldAclDecision.empty();
        decision.setAccess("departmentId", FieldAccessLevel.READ_ONLY, null);
        when(permissions.resolve(CONFIG_KEY)).thenReturn(decision);
        Map<String, Object> update = new LinkedHashMap<>(Map.of("secret_dept", 73, "name", "PO-003"));
        pipeline.applyFieldAclWrite(update, config);
        assertThat(update).containsExactlyEntriesOf(Map.of("name", "PO-003"));

        decision.setAccess("departmentId", FieldAccessLevel.HIDDEN, null);
        assertThatThrownBy(() -> pipeline.assertFieldAclQuery(config, Map.of("secret_dept", 73), null))
                .isInstanceOf(BusinessException.class);
    }

    private DynamicCrudExcelService exportService() {
        StaticListableBeanFactory beans = new StaticListableBeanFactory();
        beans.addBean("worker", worker);
        beans.addBean("permissions", permissions);
        return new DynamicCrudExcelService(crud, json, new DynamicCrudExcelValueAdapter(json, null),
                beans.getBeanProvider(ExcelConfigProvider.class),
                beans.getBeanProvider(DynamicCrudAsyncExportWorker.class), tasks, files,
                dataScopes, beans.getBeanProvider(IFieldPermissionService.class));
    }

    private void configureWorkbookInput(AiCrudConfig config) {
        FieldAclDecision decision = FieldAclDecision.empty();
        decision.setAccess("amount", FieldAccessLevel.HIDDEN, null);
        decision.setAccess("departmentId", FieldAccessLevel.MASKED, FieldAclDecision.MaskRule.builder()
                .field("departmentId").maskRule("ALL_STAR").build());
        when(permissions.resolve(CONFIG_KEY)).thenAnswer(invocation -> {
            assertThat(SessionHelper.getRoleIds()).containsExactly(41L);
            assertThat(SessionHelper.getTenantId()).isEqualTo(3L);
            return decision;
        });
        when(crud.getRuntimeConfig(CONFIG_KEY)).thenReturn(config);
        when(dataScopes.getCurrentUserDataScope("ai:business:" + CONFIG_KEY)).thenReturn(objectScope);
        when(crud.countExportRows(eq(CONFIG_KEY), any(), eq(objectScope))).thenReturn(2L);
        when(tasks.selectConfigValue(3L, "sys.export.async.threshold")).thenReturn("1");
        when(tasks.insert(any(AiCrudExportTask.class))).thenAnswer(invocation -> {
            AiCrudExportTask task = invocation.getArgument(0);
            task.setId(TASK_ID);
            when(tasks.selectById(TASK_ID)).thenReturn(task);
            return 1;
        });
        when(crud.selectExportPageRows(eq(CONFIG_KEY), any(), eq(1), eq(1000), eq(objectScope)))
                .thenAnswer(invocation -> runtimeRows(config));
    }

    private List<Map<String, Object>> runtimeRows(AiCrudConfig config) {
        assertThat(TenantContextHolder.getTenantId()).isEqualTo(3L);
        Map<String, Object> row = new LinkedHashMap<>(Map.of(
                "name", "PO-001", "amount", 720, "secret_dept", 123, "departmentName", "机密部门"));
        Map<String, Object> second = new LinkedHashMap<>(row);
        second.put("name", "PO-002");
        List<Map<String, Object>> rows = List.of(row, second);
        pipeline.applyRead(rows, config);
        assertThat(row).doesNotContainKeys("amount", "secret_dept", "departmentName");
        assertThat(row.get("departmentId")).isEqualTo("****");
        return rows;
    }

    private void configureUpload() throws Exception {
        when(files.upload(any(InputStream.class), anyString(), anyString(), anyString(), eq("58"),
                isNull(), eq(true), anyLong())).thenAnswer(invocation -> {
            try (var workbook = WorkbookFactory.create(invocation.<InputStream>getArgument(0))) {
                var sheet = workbook.getSheetAt(0);
                assertThat(sheet.getRow(0).getLastCellNum()).isEqualTo((short) 2);
                assertThat(sheet.getRow(0).getCell(0).getStringCellValue()).isEqualTo("单号");
                assertThat(sheet.getRow(0).getCell(1).getStringCellValue()).isEqualTo("部门");
                assertThat(sheet.getRow(1).getCell(0).getStringCellValue()).isEqualTo("PO-001");
                assertThat(sheet.getRow(1).getCell(1).getStringCellValue()).isEqualTo("****");
                assertThat(sheet.getRow(2).getCell(1).getStringCellValue()).isEqualTo("****");
            }
            return FileMetadata.builder().fileId("field-acl-fixture-workbook").fileSize(100L).build();
        });
    }

    private static AiCrudConfig config() {
        AiCrudConfig config = new AiCrudConfig();
        config.setConfigKey(CONFIG_KEY);
        config.setObjectCode(CONFIG_KEY);
        config.setTenantId(3L);
        config.setColumnsSchema("""
                [{"prop":"name","label":"单号"},{"prop":"amount","label":"金额"},
                 {"prop":"departmentId","label":"部门"}]
                """);
        config.setModelSchema("""
                {"fields":[{"field":"departmentId","columnName":"secret_dept","dataType":"bigint"}]}
                """);
        config.setTransConfig("""
                {"departmentId":{"dictType":"sys_dept","targetField":"departmentName"}}
                """);
        return config;
    }
}
