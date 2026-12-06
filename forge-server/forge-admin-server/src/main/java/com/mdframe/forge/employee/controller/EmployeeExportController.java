package com.mdframe.forge.employee.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.bean.BeanUtil;
import com.alibaba.excel.EasyExcel;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mdframe.forge.employee.EmployeeAccess;
import com.mdframe.forge.employee.dto.EmployeeQuery;
import com.mdframe.forge.employee.entity.Employee;
import com.mdframe.forge.employee.service.IEmployeeService;
import com.mdframe.forge.plugin.system.permissionpreview.PageOperationAccess;
import com.mdframe.forge.starter.core.annotation.api.ApiPermissionIgnore;
import com.mdframe.forge.starter.core.annotation.crypto.ApiDecrypt;
import com.mdframe.forge.starter.core.annotation.crypto.ApiEncrypt;
import com.mdframe.forge.starter.core.annotation.log.OperationLog;
import com.mdframe.forge.starter.core.domain.OperationType;
import com.mdframe.forge.starter.core.domain.RespInfo;
import com.mdframe.forge.starter.core.exception.BusinessException;
import com.mdframe.forge.starter.core.session.SessionHelper;
import com.mdframe.forge.starter.datascope.fieldacl.FieldAclCatalog;
import com.mdframe.forge.starter.datascope.fieldacl.FieldAclSupport;
import com.mdframe.forge.starter.datascope.model.FieldAclDecision;
import com.mdframe.forge.starter.datascope.service.IFieldPermissionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping(EmployeeAccess.ROOT)
@ApiDecrypt
@RequiredArgsConstructor
public class EmployeeExportController {

    private static final MediaType XLSX = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
    private static final TypeReference<Map<String, Object>> ROW_TYPE = new TypeReference<>() { };

    private final IEmployeeService employees;
    private final IFieldPermissionService fieldPermissions;
    private final FieldAclCatalog catalog;
    private final PageOperationAccess operations;
    private final ObjectMapper json;

    @GetMapping(EmployeeAccess.EXPORT_PATH + "/availability")
    @ApiPermissionIgnore
    @ApiEncrypt
    public RespInfo<Boolean> availability() {
        StpUtil.checkLogin();
        return RespInfo.success(operations.resolve(SessionHelper.getLoginUser(), EmployeeAccess.EXPORT_ACTION).allowed());
    }

    @PostMapping(EmployeeAccess.EXPORT_PATH)
    @SaCheckPermission(EmployeeAccess.EXPORT_PERMISSION)
    @OperationLog(module = "员工管理", type = OperationType.EXPORT, desc = "导出员工列表")
    public ResponseEntity<byte[]> export(@Valid @RequestBody EmployeeQuery query) {
        if (!operations.resolve(SessionHelper.getLoginUser(), EmployeeAccess.EXPORT_ACTION).allowed()) {
            throw new NotPermissionException(EmployeeAccess.EXPORT_PERMISSION);
        }
        FieldAclDecision decision = fieldPermissions.resolve(EmployeeAccess.OBJECT_CODE);
        FieldAclSupport.assertReadableQueryFields(BeanUtil.beanToMap(query, false, true).keySet(),
                decision.blockedQueryFields());
        List<FieldAclCatalog.Field> columns = visibleColumns(decision);
        List<List<Object>> data = employees.selectEmployeeExportRows(query).stream()
                .map(employee -> exportRow(employee, columns, decision)).toList();
        ByteArrayOutputStream workbook = new ByteArrayOutputStream();
        List<List<String>> headers = columns.stream().map(field -> List.of(field.label())).toList();
        EasyExcel.write(workbook).head(headers).sheet("员工").doWrite(data);
        return ResponseEntity.ok().contentType(XLSX)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("员工管理.xlsx", StandardCharsets.UTF_8).build().toString())
                .body(workbook.toByteArray());
    }

    private List<FieldAclCatalog.Field> visibleColumns(FieldAclDecision decision) {
        FieldAclCatalog.Target target = catalog.findTarget(SessionHelper.getTenantId(), EmployeeAccess.OBJECT_CODE);
        if (target == null) {
            throw new BusinessException("员工管理的字段目录未加载");
        }
        List<FieldAclCatalog.Field> columns = target.fields().stream()
                .filter(field -> !decision.isHidden(field.code())).toList();
        if (columns.isEmpty()) {
            throw new BusinessException("当前角色没有可导出的员工字段");
        }
        return columns;
    }

    private List<Object> exportRow(Employee employee, List<FieldAclCatalog.Field> columns, FieldAclDecision decision) {
        Map<String, Object> row = json.convertValue(employee, ROW_TYPE);
        FieldAclSupport.applyReadMap(row, decision);
        return columns.stream().map(field -> exportCell(row.get(field.code()))).toList();
    }

    private static Object exportCell(Object value) {
        return value instanceof Number || value instanceof Boolean || value == null ? value : value.toString();
    }
}
