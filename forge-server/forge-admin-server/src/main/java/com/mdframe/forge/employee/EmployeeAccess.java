package com.mdframe.forge.employee;

import com.mdframe.forge.employee.mapper.EmployeeMapper;
import com.mdframe.forge.plugin.system.permissionpreview.PermissionPreviewBinding;
import com.mdframe.forge.plugin.system.permissionpreview.PermissionPreviewBinding.Action;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration(proxyBeanMethods = false)
public class EmployeeAccess {

    public static final String OBJECT_CODE = "employee";
    public static final String PAGE_COMPONENT = "employee/index";
    public static final String ROOT = "/employee";
    public static final String EXPORT_PATH = "/export";
    public static final String EXPORT_PERMISSION = "employee:export";
    public static final Action EXPORT_ACTION = new Action(
            "export", "导出", "POST", ROOT + EXPORT_PATH, EXPORT_PERMISSION);

    @Bean
    PermissionPreviewBinding employeePermissionPreviewBinding() {
        return new PermissionPreviewBinding(PAGE_COMPONENT, OBJECT_CODE, EmployeeMapper.class.getName() + ".selectScoped",
                List.of(
                        new Action("list", "查看列表", "GET", ROOT + "/page", ""),
                        new Action("detail", "查看详情", "POST", ROOT + "/getById", ""),
                        EXPORT_ACTION,
                        new Action("create", "新增", "POST", ROOT + "/add", ""),
                        new Action("edit", "编辑", "POST", ROOT + "/edit", "", "按单据的数据范围和字段权限校验"),
                        new Action("delete", "删除", "POST", ROOT + "/remove/{id}", "", "按单据的数据范围校验"),
                        new Action("batchDelete", "批量删除", "POST", ROOT + "/removeBatch", "",
                                "按所选单据的数据范围校验")));
    }
}
