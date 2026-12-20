package com.mdframe.forge.employee.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mdframe.forge.employee.EmployeeAccess;
import com.mdframe.forge.employee.dto.EmployeeDTO;
import com.mdframe.forge.employee.dto.EmployeeQuery;
import com.mdframe.forge.employee.entity.Employee;
import com.mdframe.forge.employee.service.IEmployeeService;
import com.mdframe.forge.starter.core.annotation.crypto.ApiDecrypt;
import com.mdframe.forge.starter.core.annotation.crypto.ApiEncrypt;
import com.mdframe.forge.starter.core.domain.PageQuery;
import com.mdframe.forge.starter.core.domain.RespInfo;
import com.mdframe.forge.starter.core.annotation.log.OperationLog;
import com.mdframe.forge.starter.core.domain.OperationType;
import com.mdframe.forge.starter.datascope.fieldacl.FieldAcl;
import com.mdframe.forge.starter.datascope.fieldacl.FieldAclSupport;
import com.mdframe.forge.starter.datascope.service.IFieldPermissionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 员工信息表Controller
 *
 * @author Forge Generator
 * @date 2026-04-26 19:08:42
 */
@RestController
@RequestMapping(EmployeeAccess.ROOT)
@RequiredArgsConstructor
@ApiDecrypt
@ApiEncrypt
@FieldAcl(objectCode = EmployeeAccess.OBJECT_CODE, label = "员工管理", pageComponent = EmployeeAccess.PAGE_COMPONENT, fields = {
        @FieldAcl.Field(code = "empName", label = "姓名", type = "input", required = true),
        @FieldAcl.Field(code = "empNo", label = "工号", type = "input", required = true),
        @FieldAcl.Field(code = "deptId", label = "部门", type = "reference", required = true, aliases = {"deptName", "deptIdName"}),
        @FieldAcl.Field(code = "position", label = "职位", type = "input", required = true),
        @FieldAcl.Field(code = "hireDate", label = "入职日期", type = "date", required = true),
        @FieldAcl.Field(code = "phone", label = "手机号", type = "phone", required = true),
        @FieldAcl.Field(code = "email", label = "邮箱", type = "email", required = true),
        @FieldAcl.Field(code = "status", label = "状态", type = "select", required = true, aliases = "statusName")
})
public class EmployeeController {

    private final IEmployeeService employeeService;
    private final IFieldPermissionService fieldPermissions;

    /**
     * 分页查询员工信息表列表
     */
    @GetMapping("/page")
    @OperationLog(module = "员工信息表管理", type = OperationType.QUERY, desc = "分页查询员工信息表列表")
    public RespInfo<Page<Employee>> page(PageQuery pageQuery, EmployeeQuery query, @RequestParam Map<String, String> params) {
        FieldAclSupport.assertReadableQueryFields(params.keySet(),
                fieldPermissions.resolve(EmployeeAccess.OBJECT_CODE).blockedQueryFields());
        Page<Employee> page = employeeService.selectEmployeePage(pageQuery, query);
        return RespInfo.success(page);
    }

    /**
     * 查询员工信息表列表
     */
    @GetMapping("/list")
    @OperationLog(module = "员工信息表管理", type = OperationType.QUERY, desc = "查询员工信息表列表")
    public RespInfo<List<Employee>> list(EmployeeQuery query, @RequestParam Map<String, String> params) {
        FieldAclSupport.assertReadableQueryFields(params.keySet(),
                fieldPermissions.resolve(EmployeeAccess.OBJECT_CODE).blockedQueryFields());
        List<Employee> list = employeeService.selectEmployeeList(query);
        return RespInfo.success(list);
    }

    /**
     * 根据ID查询员工信息表详情
     */
    @PostMapping("/getById")
    public RespInfo<Employee> getById(@RequestParam Long id) {
        Employee employee = employeeService.selectEmployeeById(id);
        return RespInfo.success(employee);
    }

    /**
     * 新增员工信息表
     */
    @PostMapping("/add")
    @OperationLog(module = "员工信息表管理", type = OperationType.ADD, desc = "新增员工信息表")
    public RespInfo<Void> add(@Valid @RequestBody EmployeeDTO dto) {
        boolean result = employeeService.insertEmployee(dto);
        return result ? RespInfo.success() : RespInfo.error("新增失败");
    }

    /**
     * 修改员工信息表
     */
    @PostMapping("/edit")
    @OperationLog(module = "员工信息表管理", type = OperationType.UPDATE, desc = "修改员工信息表")
    public RespInfo<Void> edit(@Valid @RequestBody EmployeeDTO dto) {
        boolean result = employeeService.updateEmployee(dto);
        return result ? RespInfo.success() : RespInfo.error("修改失败");
    }

    /**
     * 删除员工信息表
     */
    @PostMapping("/remove/{id}")
    @OperationLog(module = "员工信息表管理", type = OperationType.DELETE, desc = "删除员工信息表")
    public RespInfo<Void> remove(@PathVariable Long id) {
        boolean result = employeeService.deleteEmployeeById(id);
        return result ? RespInfo.success() : RespInfo.error("删除失败");
    }

    /**
     * 批量删除员工信息表
     */
    @PostMapping("/removeBatch")
    @OperationLog(module = "员工信息表管理", type = OperationType.DELETE, desc = "批量删除员工信息表")
    public RespInfo<Void> removeBatch(@RequestBody Long[] ids) {
        boolean result = employeeService.deleteEmployeeByIds(ids);
        return result ? RespInfo.success() : RespInfo.error("批量删除失败");
    }
}
